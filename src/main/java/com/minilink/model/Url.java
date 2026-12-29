package com.minilink.model;

import java.time.LocalDateTime;

public class Url {
    private Long id;
    private String shortCode;
    private String originalUrl;
    private String title;
    private LocalDateTime createdAt;
    private LocalDateTime expiresAt;
    private boolean active = true;
    private int redirectType = 302;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getShortCode() { return shortCode; }
    public void setShortCode(String shortCode) { this.shortCode = shortCode; }

    public String getOriginalUrl() { return originalUrl; }
    public void setOriginalUrl(String originalUrl) { this.originalUrl = originalUrl; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getExpiresAt() { return expiresAt; }
    public void setExpiresAt(LocalDateTime expiresAt) { this.expiresAt = expiresAt; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    public int getRedirectType() { return redirectType; }
    public void setRedirectType(int redirectType) { this.redirectType = redirectType; }
}