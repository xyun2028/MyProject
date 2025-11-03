package com.example.sse.jwt.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

@ConfigurationProperties(prefix = "sse.jwt")
public class SseJwtProperties {
    
    private boolean enabled = false;
    
    private String secret;
    
    private String publicKey;
    
    private List<String> acceptedAlgorithms = new ArrayList<>();
    
    private String userIdClaim = "sub";
    
    private String headerName = "Authorization";
    
    private String headerPrefix = "Bearer ";
    
    public boolean isEnabled() {
        return enabled;
    }
    
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }
    
    public String getSecret() {
        return secret;
    }
    
    public void setSecret(String secret) {
        this.secret = secret;
    }
    
    public String getPublicKey() {
        return publicKey;
    }
    
    public void setPublicKey(String publicKey) {
        this.publicKey = publicKey;
    }
    
    public List<String> getAcceptedAlgorithms() {
        return acceptedAlgorithms;
    }
    
    public void setAcceptedAlgorithms(List<String> acceptedAlgorithms) {
        this.acceptedAlgorithms = acceptedAlgorithms;
    }
    
    public String getUserIdClaim() {
        return userIdClaim;
    }
    
    public void setUserIdClaim(String userIdClaim) {
        this.userIdClaim = userIdClaim;
    }
    
    public String getHeaderName() {
        return headerName;
    }
    
    public void setHeaderName(String headerName) {
        this.headerName = headerName;
    }
    
    public String getHeaderPrefix() {
        return headerPrefix;
    }
    
    public void setHeaderPrefix(String headerPrefix) {
        this.headerPrefix = headerPrefix;
    }
}
