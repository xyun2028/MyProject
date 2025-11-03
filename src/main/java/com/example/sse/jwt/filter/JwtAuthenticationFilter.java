package com.example.sse.jwt.filter;

import com.example.sse.jwt.auth.JwtTokenValidator;
import com.example.sse.jwt.auth.UserIdentityResolver;
import com.example.sse.jwt.config.SseJwtProperties;
import com.example.sse.jwt.context.SseAuthentication;
import com.example.sse.jwt.context.SseAuthenticationContext;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Map;

public class JwtAuthenticationFilter extends OncePerRequestFilter {
    
    private static final Logger logger = LoggerFactory.getLogger(JwtAuthenticationFilter.class);
    
    private final SseJwtProperties properties;
    private final JwtTokenValidator tokenValidator;
    private final UserIdentityResolver identityResolver;
    
    public JwtAuthenticationFilter(
            SseJwtProperties properties,
            JwtTokenValidator tokenValidator,
            UserIdentityResolver identityResolver) {
        this.properties = properties;
        this.tokenValidator = tokenValidator;
        this.identityResolver = identityResolver;
    }
    
    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        
        if (!properties.isEnabled()) {
            filterChain.doFilter(request, response);
            return;
        }
        
        try {
            String token = extractToken(request);
            
            if (token == null) {
                logger.debug("No JWT token found in request");
                sendUnauthorized(response, "Missing authentication token");
                return;
            }
            
            JwtTokenValidator.ValidationResult result = tokenValidator.validate(token);
            
            if (!result.isValid()) {
                logger.debug("JWT token validation failed: {}", result.getErrorMessage());
                sendUnauthorized(response, result.getErrorMessage());
                return;
            }
            
            Map<String, Object> claims = result.getClaims();
            String userId = identityResolver.resolveUserId(claims);
            String userName = identityResolver.resolveUserName(claims);
            
            SseAuthentication authentication = new SseAuthentication(userId, userName, claims);
            SseAuthenticationContext.set(authentication);
            
            logger.debug("Successfully authenticated user: {}", userId);
            
            filterChain.doFilter(request, response);
            
        } catch (Exception e) {
            logger.error("Error during JWT authentication", e);
            sendUnauthorized(response, "Authentication error");
        } finally {
            SseAuthenticationContext.clear();
        }
    }
    
    private String extractToken(HttpServletRequest request) {
        String header = request.getHeader(properties.getHeaderName());
        
        if (header == null || header.isEmpty()) {
            return null;
        }
        
        String prefix = properties.getHeaderPrefix();
        if (prefix != null && !prefix.isEmpty() && header.startsWith(prefix)) {
            return header.substring(prefix.length()).trim();
        }
        
        return header.trim();
    }
    
    private void sendUnauthorized(HttpServletResponse response, String message) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json");
        response.getWriter().write("{\"error\": \"" + message + "\"}");
    }
}
