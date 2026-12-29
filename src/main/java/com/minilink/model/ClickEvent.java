package com.minilink.model;

public record ClickEvent (long urlId, String referer, String userAgent, String ipHash){
}
