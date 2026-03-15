package com.example.demo.enums;

public enum HeaderKey {
    ContentType("Content-Type"),
    ContentLength("Content-Length"),
    Connection("Connection"),
    TransferEncoding("Transfer-Encoding"),
    AcceptEncoding("Accept-Encoding"),
    ContentEncoding("Content-Encoding"),
    SetCookie("Set-Cookie");

    public final String value;
    HeaderKey (String value) {
        this.value = value;
    }
}