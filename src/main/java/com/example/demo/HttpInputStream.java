package com.example.demo;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.util.Map;

import static com.example.demo.enums.HeaderKey.ContentLength;


public class HttpInputStream extends InputStream {
    private Reader source;
    private int byteRemaining;

    private boolean chunked = false;

    public HttpInputStream(Reader source, Map<String, String> headers) throws IOException {
        this.source = source;
        String contentLength = headers.get(ContentLength.value).trim();
        if(contentLength != null) {
            try {
                byteRemaining = Integer.parseInt(contentLength);
            } catch (NumberFormatException e ) {
                throw new IOException("Malformed or missing 'Content-Length'");
            }
        } else if ("chunked".equals(headers.get("Transfer-Encoding"))) {
            chunked = true;
            byteRemaining = parseChunkSize();
        }
    }

    private int parseChunkSize() throws IOException {
        int b;
        int size = 0;
        while( (b = source.read()) != '\r') {
            size = (size << 4)	|
                    (( b > '9') ?
                            (( b > 'F')) ?
                                    (b - 'a'  + 10 ) :
                                    (b - 'A'  + 10 ) :
                            (b - '0'));
        }
        /** consume trailing \n */
        if (source.read() != '\n') {
            throw  new IOException("Malformed or missing chunk encoding.");
        }
        return size;
    }

    @Override
    public int read() throws IOException {
        if(byteRemaining == 0) {
            if(!chunked) {
                return -1;
            }else {
                /**Read all until EOS (end of stream) */
                if ( source.read() != '\r' || source.read() != '\n') {
                    throw  new IOException("Malformed or missing chunk encoding.");
                }
                byteRemaining = parseChunkSize();
                if(byteRemaining == 0) {
                    return -1;
                }
            }
        }
        byteRemaining--;
        /** source is referring to Socket InputStream */
        return source.read();
    }
}
