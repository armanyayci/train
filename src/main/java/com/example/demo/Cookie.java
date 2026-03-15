package com.example.demo;


import java.text.SimpleDateFormat;
import java.util.Date;


public class Cookie {
    final private String name;
    final private String value;
    private final Date expires;
    private final Integer maxAge;
    private final String domain;
    private final String path;
    private final boolean secure;
    private final boolean httpOnly;
    private final String sameSite;

    public Cookie(String name, String value, Date expires, Integer maxAge, String domain, String path, boolean secure, boolean httpOnly, String sameSite) {
        this.name = name;
        this.value = value;
        this.expires = expires;
        this.maxAge = maxAge;
        this.domain = domain;
        this.path = path;
        this.secure = secure;
        this.httpOnly = httpOnly;
        this.sameSite = sameSite;
    }
    @Override
    public String toString() {
        StringBuilder stringBuilder = new StringBuilder();
        stringBuilder.append(name + "=" + value) ;
        if(expires != null ) {
            SimpleDateFormat fmt = new SimpleDateFormat("EEE, dd MM yyyy HH:mm:ss");
            stringBuilder.append("; Expires=" + fmt.format(expires));
        }
        if(maxAge != null) {
            stringBuilder.append("; Max-Age=" + maxAge);
        }
        if(domain != null) {
            stringBuilder.append("; Domain=" + domain);
        }
        if(path!= null) {
            stringBuilder.append("; Path=" + path);
        }
        if(secure) {
            stringBuilder.append("; Secure" );
        }
        if(httpOnly) {
            stringBuilder.append("; HttpOnly" );
        }
        if(sameSite != null ) {
            stringBuilder.append("; SameSite=" + sameSite );
        }
        return stringBuilder.toString();
    }
}
