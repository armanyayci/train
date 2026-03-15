package com.example.demo;

import com.example.demo.enums.HttpMethod;

import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.example.demo.enums.HeaderKey.ContentType;
import static com.example.demo.enums.HttpMethod.GET;
import static com.example.demo.enums.HttpMethod.POST;


public class HttpServer{

    private Map<String, Map<String, Handler> > handlers;
    private final List<Filter> filters;
    final private int port;
    public HttpServer() {
        this.port = 8888;
        this.handlers = new HashMap<>();
        this.filters = new ArrayList<>();
    }

    public HttpServer(int port) {
        this.port = port;
        this.handlers = new HashMap<>();
        this.filters = new ArrayList<>();
    }


    public void start() throws IOException {
        try (ServerSocket socket = new ServerSocket(this.port)) {
            Log.info("Listing on port: " + this.port);
            Socket client;
            /* keep the connection alive */
            while((client = socket.accept())!= null) {
                Log.write("Received connection from " + client.getRemoteSocketAddress().toString(), true);
                SocketHandler handler = new SocketHandler(client, handlers, filters);
                Thread t = new Thread(handler);
                t.start();
            }
        } catch (SocketTimeoutException e) {
            Log.write(e.getMessage(), true);
        }

    }

    public void addHandler(HttpMethod method, String path, Handler handler) {
        Map<String, Handler> methodHandlers = handlers.computeIfAbsent(method.name(), k -> new HashMap<>());
        methodHandlers.put(path, handler);
    }

    public void addFilter(Filter filter) {
        filters.add(filter);
    }
    public static void main(String[] args) {
        HttpServer server = new HttpServer(8080);
        try{

            server.addHandler(GET, "/hello", ((request, response) -> {
                        String msg = "It works, " + request.getParameter("name");
                        response.setResponseCode(200, "OK");
                        response.addHeader(ContentType, "text/plain");
                        response.addBody(msg);
                    })
            );

            server.addHandler(POST, "/login", ((request, response) -> {
                StringBuilder stringBuilder = new StringBuilder();
                BufferedReader bufR = new BufferedReader(new InputStreamReader(request.getBody()));
                String line;
                while( (line = bufR.readLine()) != null){
                    stringBuilder.append(line);
                }
                String[] components = stringBuilder.toString().split("&");
                Map<String, String> urlParam = new HashMap<>();
                for(String part : components) {
                    String[] pieces = part.split("=")	;
                    urlParam.put(pieces[0], pieces[1]);
                }
                String msg = "Welcome, " + urlParam.get("username");
                response.setResponseCode(200, "OK");
                response.addHeader(ContentType, "text/plain");
                response.addBody(msg);
            }));

            server.addHandler(POST, "/chunked", ((request, response) -> {
                response.setResponseCode(200, "OK");
                response.addHeader(ContentType, "text/plain");
                OutputStream chunkedBody = response.startChunkedBody();
                try (InputStream bodyStream = request.getBody();
                     InputStreamReader reader = new InputStreamReader(bodyStream)) {
                    char[] buffer = new char[512];
                    int read;
                    while ((read = reader.read(buffer)) != -1) {
                        String chunk = new String(buffer, 0, read);
                        chunkedBody.write(chunk.getBytes());
                    }
                }
                chunkedBody.write("\n".getBytes());
                chunkedBody.write("--end--\n".getBytes());
                chunkedBody.close();
            }));

            server.addHandler(GET, "/protected", (request, response) -> {
                response.setResponseCode(200, "OK");
                response.addHeader(ContentType, "text/plain");
                response.addBody("Protected content accessed successfully.");
            });

            server.addFilter((request, response) -> {
                if ("/protected".equals(request.getPath())) {
                    String apiKey = request.getHeader("X-Api-Key");
                    if (apiKey == null || !"secret-key".equals(apiKey.trim())) {
                        response.setResponseCode(401, "Unauthorized");
                        response.addHeader(ContentType, "text/plain");
                        response.addBody("Missing or invalid X-Api-Key");
                        response.send();
                        return false;
                    }
                }
                return true;
            });

            server.start();
        } catch	(IOException e ) {
            Log.write(e.getMessage(), true);
        } finally {
            System.out.println("Server shutting down.");
        }
    }
}
