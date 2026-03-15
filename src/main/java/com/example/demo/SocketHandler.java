package com.example.demo;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.util.List;
import java.util.Map;

import static com.example.demo.enums.HeaderKey.AcceptEncoding;
import static com.example.demo.enums.HeaderKey.Connection;



public class SocketHandler implements Runnable {
    private Socket socket;
    private Map<String, Map<String, Handler>> handlers;
    private final List<Filter> filters;

    public SocketHandler(Socket socket, Map<String, Map<String, Handler>> handlers, List<Filter> filters) {
        this.socket = socket;
        this.handlers = handlers;
        this.filters = filters;
    }

    public void respond(int statusCode, String message, OutputStream out) throws IOException {
        String responseMsg = "HTTP/1.1 " + statusCode + " " + message + "\r\n\r\n";
        Log.write(responseMsg, true);
        out.write(responseMsg.getBytes());
    }


    @Override
    public void run() {
        BufferedReader in = null;
        OutputStream out = null;

        try {
            socket.setSoTimeout(10000);
            in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            out = socket.getOutputStream();

            boolean done = false;

            while (!done) {
                Request request = new Request(in);
                try {
                    if (!request.parse()) {
                        break;
                    }
                } catch (SocketTimeoutException e) {
                    break;
                }
                if ("close".equalsIgnoreCase(request.getHeader(Connection.value))) {
                    done = true;
                }

                Response response = new Response(out);
                String acceptEncoding = request.getHeader(AcceptEncoding.value);
                if (acceptEncoding != null && acceptEncoding.toLowerCase().contains("gzip")) {
                    response.setUseGzip(true);
                }

                boolean filtersPassed = true;
                for (Filter filter : filters) {
                    if (!filter.doFilter(request, response)) {
                        filtersPassed = false;
                        break;
                    }
                }

                if (!filtersPassed) {
                    if (done) break;
                    continue;
                }

                boolean foundHandler = false;
                Map<String, Handler> methodsHandler = handlers.get(request.getMethod());
                if (methodsHandler == null) {
                    respond(405, "Method not supported", out);
                    return;
                }

                for (String handlerPath : methodsHandler.keySet()) {
                    if (handlerPath.equals(request.getPath())) {
                        methodsHandler.get(request.getPath()).handle(request, response);
                        response.send();
                        foundHandler = true;
                        break;
                    }
                }
                if (!foundHandler) {
                    if (methodsHandler.get("/*") != null) {
                        methodsHandler.get("/*").handle(request, response);
                        response.send();
                    } else {
                        respond(404, "Not Found.", out);
                    }
                }
            }
        } catch (IOException e) {
            System.out.println(e.getMessage());
        } finally {
            Log.save(true);
        }

    }
}
