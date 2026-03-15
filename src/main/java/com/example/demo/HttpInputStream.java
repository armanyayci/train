package com.example.demo;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.util.Map;

import static com.example.demo.enums.HeaderKey.ContentLength;


public class HttpInputStream extends InputStream {
    private final Reader source;
    private int byteRemaining;

    private boolean chunked = false;
    private boolean endOfChunks = false;
    private boolean expectChunkTerminator = false;

    public HttpInputStream(Reader source, Map<String, String> headers) throws IOException {
        this.source = source;
        String transferEncoding = getHeaderValue(headers, "Transfer-Encoding");
        if (transferEncoding != null && transferEncoding.toLowerCase().contains("chunked")) {
            chunked = true;
            byteRemaining = 0;
            return;
        }
        String contentLength = getHeaderValue(headers, ContentLength.value);
        if (contentLength != null && !contentLength.isBlank()) {
            try {
                byteRemaining = Integer.parseInt(contentLength.trim());
            } catch (NumberFormatException e) {
                throw new IOException("Malformed or missing 'Content-Length'");
            }
        } else {
            byteRemaining = 0;
        }
    }

    private String getHeaderValue(Map<String, String> headers, String headerName) {
        for (Map.Entry<String, String> entry : headers.entrySet()) {
            if (entry.getKey().equalsIgnoreCase(headerName)) {
                return entry.getValue();
            }
        }
        return null;
    }

    private int readChunkSize() throws IOException {
        String line = readLineFromSource();
        int separator = line.indexOf(';');
        String sizeToken = (separator == -1 ? line : line.substring(0, separator)).trim();
        if (sizeToken.isEmpty()) {
            throw new IOException("Malformed or missing chunk size.");
        }
        try {
            return Integer.parseInt(sizeToken, 16);
        } catch (NumberFormatException e) {
            throw new IOException("Malformed or missing chunk size.");
        }
    }

    private String readLineFromSource() throws IOException {
        StringBuilder builder = new StringBuilder();
        int b;
        while ((b = source.read()) != -1) {
            if (b == '\r') {
                int next = source.read();
                if (next != '\n') {
                    throw new IOException("Malformed or missing chunk encoding.");
                }
                return builder.toString();
            }
            builder.append((char) b);
        }
        throw new IOException("Malformed or missing chunk encoding.");
    }

    private void consumeChunkTerminator() throws IOException {
        int cr = source.read();
        int lf = source.read();
        if (cr != '\r' || lf != '\n') {
            throw new IOException("Malformed or missing chunk encoding.");
        }
    }

    private void consumeTrailers() throws IOException {
        while (true) {
            String line = readLineFromSource();
            if (line.isEmpty()) {
                return;
            }
        }
    }

    @Override
    public int read() throws IOException {
        if (!chunked) {
            if (byteRemaining == 0) {
                return -1;
            }
            int next = source.read();
            if (next == -1) {
                return -1;
            }
            byteRemaining--;
            return next;
        }
        if (endOfChunks) {
            return -1;
        }
        if (byteRemaining == 0) {
            if (expectChunkTerminator) {
                consumeChunkTerminator();
                expectChunkTerminator = false;
            }
            int nextChunkSize = readChunkSize();
            if (nextChunkSize == 0) {
                consumeTrailers();
                endOfChunks = true;
                return -1;
            }
            byteRemaining = nextChunkSize;
            expectChunkTerminator = true;
        }
        int next = source.read();
        if (next == -1) {
            endOfChunks = true;
            return -1;
        }
        byteRemaining--;
        return next;
    }
}
