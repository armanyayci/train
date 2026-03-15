package com.example.demo;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.StringTokenizer;


public class Request {
    private String method;
    private String path;
    private String fullUrl;
    final private Map<String, String> headers = new HashMap<>();
    final private Map<String, String> queryParam = new HashMap<>();
    final private Map<String, String> cookies = new HashMap<>();
    final private BufferedReader in;

    public Request(BufferedReader in) {
        this.in = in;
    }

    public String getMethod() {
        return method;
    }

    public String getPath() {
        return path;
    }

    public String getFullUrl() {
        return fullUrl;
    }

    public String getHeader(String headerName) {
        String value = headers.get(headerName);
        if (value != null) {
            return value;
        }
        for (Map.Entry<String, String> entry : headers.entrySet()) {
            if (entry.getKey().equalsIgnoreCase(headerName)) {
                return entry.getValue();
            }
        }
        return null;
    }

    public String getParameter(String paramName) {
        return queryParam.get(paramName);
    }

    public String getCookie(String cookieName) {
        return cookies.get(cookieName);
    }


    public InputStream getBody() throws IOException {
        return new HttpInputStream(in, headers);
    }


    public boolean parse() throws IOException {
        String initialLine = in.readLine();
        if (initialLine == null || initialLine.isBlank()) {
            return false;
        }
        Log.write(initialLine, true);

        StringTokenizer token = new StringTokenizer(initialLine);

        String[] components = new String[3];
        for (int i = 0; i < components.length; i++) {
            if (token.hasMoreTokens()) {
                components[i] = token.nextToken();
            } else {
                return false;
            }
        }
        this.method = components[0];
        this.fullUrl = components[1];

        while (true) {
            String headerLine = in.readLine();
            if (headerLine == null || headerLine.isEmpty()) {
                break;
            }
            int delimiterIdx = headerLine.indexOf(":");
            if (delimiterIdx == -1) {
                return false;
            }
            headers.put(headerLine.substring(0, delimiterIdx), headerLine.substring(delimiterIdx + 1));

            String name = headerLine.substring(0, delimiterIdx);
            String value = headerLine.substring(delimiterIdx + 2);
            headers.put(name, value);
            if ("Cookie".equals(name)) {
                parseCookie(value);
            }
        }


        if (!components[1].contains("?")) {
            /* case when no query parameter */
            this.path = components[1];
        } else {
            /* case when with query parameter */
            /* we are slicing the URI by the ? */
            this.path = components[1].substring(0, components[1].indexOf("?"));
            parseQueryParam(components[1].substring(components[1].indexOf("?") + 1));
        }
        /* Home page */
        if ("/".equals(this.path)) {
            this.path = "/index.html";
        }
        return true;
    }


    public void parseQueryParam(String queryParam) {


        for (String param : queryParam.split("&")) {

            int delimiterIdx = param.indexOf("=");
            if (delimiterIdx != -1) {
                this.queryParam.put(param.substring(0, delimiterIdx), param.substring(delimiterIdx + 1));
            } else {
                this.queryParam.put(param, null);
            }
        }
    }

    public void parseCookie(String cookieString) {
        String[] cookiePairs = cookieString.split("; ");
        for (int i = 0; i < cookiePairs.length; i++) {
            System.out.println(cookiePairs[i].length());
            String[] cookieValue = cookiePairs[i].split("=");
            cookies.put(cookieValue[0], cookieValue[1]);
        }
    }

}
