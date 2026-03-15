package com.example.demo;

import com.example.demo.enums.HttpMethod;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.util.HashMap;
import java.util.Map;

import static com.example.demo.enums.HeaderKey.ContentType;
import static com.example.demo.enums.HttpMethod.*;


public class HttpServer{

    private Map<String, Map<String, Handler> > handlers;
    final private int port;
    public HttpServer() {
        this.port = 8888;
    }

    public HttpServer(int port) {
        this.port = port;
        this.handlers = new HashMap<>();
    }


    public void start() throws IOException {
        try (ServerSocket socket = new ServerSocket(this.port)) {
            Log.info("Listing on port: " + this.port);
            Socket client;
            /* keep the connection alive */
            while((client = socket.accept())!= null) {
                Log.write("Received connection from " + client.getRemoteSocketAddress().toString(), true);
                SocketHandler handler = new SocketHandler(client, handlers);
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

            server.start();
        } catch	(IOException e ) {
            Log.write(e.getMessage(), true);
        } finally {
            System.out.println("Server shutting down.");
        }
    }
}
