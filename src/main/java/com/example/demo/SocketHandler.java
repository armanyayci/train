package com.example.demo;

import com.example.demo.enums.HeaderKey;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.util.Map;

import static com.example.demo.enums.HeaderKey.Connection;



public class SocketHandler implements Runnable {
    private Socket socket;
    private Map<String, Map<String, Handler>> handlers;

    public SocketHandler(Socket socket, Map<String, Map<String, Handler>> handlers) {
        this.socket = socket;
        this.handlers = handlers;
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

                boolean foundHandler = false;
                Response response = new Response(out);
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
