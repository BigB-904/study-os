package com.studyos.bl.model;

import java.time.LocalDateTime;

public class GoogleAuthToken {
    private String tokenId;
    private String accountEmail;
    private String accessToken;
    private String encryptedRefreshToken;
    private LocalDateTime expiresAt;

    public GoogleAuthToken() {
    }

    public GoogleAuthToken(String tokenId, String accountEmail, String accessToken, String encryptedRefreshToken, LocalDateTime expiresAt) {
        this.tokenId = tokenId;
        this.accountEmail = accountEmail;
        this.accessToken = accessToken;
        this.encryptedRefreshToken = encryptedRefreshToken;
        this.expiresAt = expiresAt;
    }

    public boolean isValid() {
        if (accessToken == null || accessToken.isBlank()) {
            return false;
        }
        if (encryptedRefreshToken == null || encryptedRefreshToken.isBlank()) {
            return false;
        }
        return expiresAt == null || LocalDateTime.now().isBefore(expiresAt);
    }

    public String getTokenId() {
        return tokenId;
    }

    public void setTokenId(String tokenId) {
        this.tokenId = tokenId;
    }

    public String getAccountEmail() {
        return accountEmail;
    }

    public void setAccountEmail(String accountEmail) {
        this.accountEmail = accountEmail;
    }

    public String getAccessToken() {
        return accessToken;
    }

    public void setAccessToken(String accessToken) {
        this.accessToken = accessToken;
    }

    public String getEncryptedRefreshToken() {
        return encryptedRefreshToken;
    }

    public void setEncryptedRefreshToken(String encryptedRefreshToken) {
        this.encryptedRefreshToken = encryptedRefreshToken;
    }

    public LocalDateTime getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(LocalDateTime expiresAt) {
        this.expiresAt = expiresAt;
    }
}
