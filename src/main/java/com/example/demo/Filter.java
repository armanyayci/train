package com.example.demo;

import java.io.IOException;

public interface Filter {
    /**
     * @return true if the request should continue to the next filter or handler,
     *         false if the filter has handled the response (e.g. sent an error).
     */
    boolean doFilter(Request request, Response response) throws IOException;
}

