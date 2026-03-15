package com.example.demo;

import com.example.demo.enums.HeaderKey;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.GZIPOutputStream;

import static com.example.demo.enums.HeaderKey.*;

public class Response {
    final private OutputStream out;
    private int statusCode;
    private String statusMessage;
    /** expecting to handle multiple cookies values **/
    final private Map<String, List<String>> headers;
    private String body;
    private boolean headersSent = false;
    private boolean chunkedResponse = false;
    private boolean chunkedCompleted = false;
    private boolean useGzip = false;
    private ChunkedBodyOutputStream chunkedBodyStream;
    private GZIPOutputStream gzipStream;

    public Response(OutputStream out) {
        this.headers = new HashMap<>();
        this.out = out;

    }

    public void setUseGzip(boolean useGzip) {
        this.useGzip = useGzip;
    }

    public void setResponseCode(int statusCode, String statusMessage) {
        this.statusCode = statusCode;
        this.statusMessage = statusMessage;
    }

    public void addHeader(String headerKey, String headerValue) {
        List<String> headerValues = this.headers.computeIfAbsent(headerKey, k -> new ArrayList<>());
        headerValues.add(headerValue);
    }
    public void addHeader(HeaderKey headerKey, String headerValue) {
        List<String> headerValues = this.headers.computeIfAbsent(headerKey.value, k -> new ArrayList<>());
        headerValues.add(headerValue);
    }

    public void addBody(String body) {
        if (!chunkedResponse && !useGzip) {
            addHeader(ContentLength, Integer.toString(body.length()));
        }
        this.body = body;
    }

    public void addCookie(Cookie cookie) {
        addHeader(SetCookie, cookie.toString());
    }

    public OutputStream startChunkedBody() throws IOException {
        if (!chunkedResponse) {
            chunkedResponse = true;
            removeHeader(ContentLength.value);
            removeHeader(TransferEncoding.value);
            addHeader(TransferEncoding, "chunked");
        }
        if (!headersSent) {
            sendHeaders();
        }
        if (chunkedBodyStream == null) {
            chunkedBodyStream = new ChunkedBodyOutputStream(out);
            if (useGzip) {
                gzipStream = new GZIPOutputStream(chunkedBodyStream);
                return gzipStream;
            }
        }
        return useGzip ? gzipStream : chunkedBodyStream;
    }

    private void removeHeader(String headerKey) {
        headers.remove(headerKey);
    }

    private void sendHeaders() throws IOException {
        if (headersSent) {
            return;
        }
        addHeader(Connection, "Close");
        if (useGzip) {
            addHeader(ContentEncoding, "gzip");
        }
        if (chunkedResponse && !headers.containsKey(TransferEncoding.value)) {
            addHeader(TransferEncoding, "chunked");
        }
        String responseMsg = ("HTTP/1.1 " + this.statusCode + " " + this.statusMessage + "\r\n");
        out.write(responseMsg.getBytes(StandardCharsets.UTF_8));
        Log.write(responseMsg.trim(), true);

        for (String headerName : headers.keySet()) {
            Iterator<String> headerValues = headers.get(headerName).iterator();
            while (headerValues.hasNext()) {
                out.write((headerName + ": " + headerValues.next() + "\r\n").getBytes(StandardCharsets.UTF_8));
            }
        }
        out.write("\r\n".getBytes(StandardCharsets.UTF_8));
        headersSent = true;
    }

    private void writeChunk(byte[] data, int offset, int length) throws IOException {
        if (length <= 0) {
            return;
        }
        String sizeLine = Integer.toHexString(length) + "\r\n";
        out.write(sizeLine.getBytes(StandardCharsets.UTF_8));
        out.write(data, offset, length);
        out.write("\r\n".getBytes(StandardCharsets.UTF_8));
    }

    private void completeChunkedResponse() throws IOException {
        if (chunkedCompleted) {
            return;
        }
        if (gzipStream != null) {
            gzipStream.finish();
            gzipStream.flush();
        }
        out.write("0\r\n\r\n".getBytes(StandardCharsets.UTF_8));
        chunkedCompleted = true;
    }

    /**  "\r\n" is the CR-LF */
    public void send() throws IOException {
        if (chunkedResponse) {
            if (!headersSent) {
                sendHeaders();
            }
            if (body != null && chunkedBodyStream == null) {
                OutputStream os = startChunkedBody();
                os.write(body.getBytes(StandardCharsets.UTF_8));
            }
            completeChunkedResponse();
            return;
        }

        byte[] finalBody = body != null ? body.getBytes(StandardCharsets.UTF_8) : new byte[0];
        if (useGzip && finalBody.length > 0) {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            try (GZIPOutputStream gzos = new GZIPOutputStream(baos)) {
                gzos.write(finalBody);
            }
            finalBody = baos.toByteArray();
            removeHeader(ContentLength.value);
            addHeader(ContentLength, Integer.toString(finalBody.length));
        }

        if (!headersSent) {
            sendHeaders();
        }
        if (finalBody.length > 0) {
            out.write(finalBody);
        }
    }

    private class ChunkedBodyOutputStream extends OutputStream {
        private final OutputStream target;
        private boolean closed = false;

        private ChunkedBodyOutputStream(OutputStream target) {
            this.target = target;
        }

        @Override
        public void write(int b) throws IOException {
            byte[] buffer = {(byte) b};
            write(buffer, 0, 1);
        }

        @Override
        public void write(byte[] b, int off, int len) throws IOException {
            if (closed) {
                throw new IOException("Chunked stream already closed.");
            }
            if (len <= 0) {
                return;
            }
            writeChunk(b, off, len);
        }

        @Override
        public void close() throws IOException {
            if (closed) {
                return;
            }
            closed = true;
            completeChunkedResponse();
        }
    }
}
