package com.example.sse.jwt.filter;

import com.example.sse.jwt.auth.JwtTokenValidator;
import com.example.sse.jwt.auth.UserIdentityResolver;
import com.example.sse.jwt.config.SseJwtProperties;
import com.example.sse.jwt.context.SseAuthenticationContext;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JwtAuthenticationFilterTest {
    
    @Mock
    private HttpServletRequest request;
    
    @Mock
    private HttpServletResponse response;
    
    @Mock
    private FilterChain filterChain;
    
    @Mock
    private JwtTokenValidator tokenValidator;
    
    @Mock
    private UserIdentityResolver identityResolver;
    
    private SseJwtProperties properties;
    private JwtAuthenticationFilter filter;
    
    @BeforeEach
    void setUp() {
        properties = new SseJwtProperties();
        properties.setEnabled(true);
        filter = new JwtAuthenticationFilter(properties, tokenValidator, identityResolver);
        SseAuthenticationContext.clear();
    }
    
    @Test
    void testFilterBypassWhenDisabled() throws Exception {
        properties.setEnabled(false);
        filter = new JwtAuthenticationFilter(properties, tokenValidator, identityResolver);
        
        filter.doFilterInternal(request, response, filterChain);
        
        verify(filterChain).doFilter(request, response);
        verify(tokenValidator, never()).validate(any());
    }
    
    @Test
    void testFilterRejectsMissingToken() throws Exception {
        when(request.getHeader("Authorization")).thenReturn(null);
        
        StringWriter stringWriter = new StringWriter();
        PrintWriter writer = new PrintWriter(stringWriter);
        when(response.getWriter()).thenReturn(writer);
        
        filter.doFilterInternal(request, response, filterChain);
        
        verify(response).setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        verify(filterChain, never()).doFilter(any(), any());
        assertTrue(stringWriter.toString().contains("Missing authentication token"));
    }
    
    @Test
    void testFilterExtractsTokenWithPrefix() throws Exception {
        String token = "valid-jwt-token";
        when(request.getHeader("Authorization")).thenReturn("Bearer " + token);
        
        Map<String, Object> claims = new HashMap<>();
        claims.put("sub", "user-123");
        
        JwtTokenValidator.ValidationResult validResult = 
            JwtTokenValidator.ValidationResult.success(claims);
        when(tokenValidator.validate(token)).thenReturn(validResult);
        when(identityResolver.resolveUserId(claims)).thenReturn("user-123");
        when(identityResolver.resolveUserName(claims)).thenReturn("Test User");
        
        filter.doFilterInternal(request, response, filterChain);
        
        verify(tokenValidator).validate(token);
        verify(filterChain).doFilter(request, response);
    }
    
    @Test
    void testFilterExtractsTokenWithoutPrefix() throws Exception {
        properties.setHeaderPrefix("");
        filter = new JwtAuthenticationFilter(properties, tokenValidator, identityResolver);
        
        String token = "valid-jwt-token";
        when(request.getHeader("Authorization")).thenReturn(token);
        
        Map<String, Object> claims = new HashMap<>();
        claims.put("sub", "user-123");
        
        JwtTokenValidator.ValidationResult validResult = 
            JwtTokenValidator.ValidationResult.success(claims);
        when(tokenValidator.validate(token)).thenReturn(validResult);
        when(identityResolver.resolveUserId(claims)).thenReturn("user-123");
        when(identityResolver.resolveUserName(claims)).thenReturn("Test User");
        
        filter.doFilterInternal(request, response, filterChain);
        
        verify(tokenValidator).validate(token);
        verify(filterChain).doFilter(request, response);
    }
    
    @Test
    void testFilterRejectsInvalidToken() throws Exception {
        String token = "invalid-token";
        when(request.getHeader("Authorization")).thenReturn("Bearer " + token);
        
        JwtTokenValidator.ValidationResult invalidResult = 
            JwtTokenValidator.ValidationResult.failure("Invalid signature");
        when(tokenValidator.validate(token)).thenReturn(invalidResult);
        
        StringWriter stringWriter = new StringWriter();
        PrintWriter writer = new PrintWriter(stringWriter);
        when(response.getWriter()).thenReturn(writer);
        
        filter.doFilterInternal(request, response, filterChain);
        
        verify(response).setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        verify(filterChain, never()).doFilter(any(), any());
        assertTrue(stringWriter.toString().contains("Invalid signature"));
    }
    
    @Test
    void testFilterPopulatesAuthenticationContext() throws Exception {
        String token = "valid-token";
        when(request.getHeader("Authorization")).thenReturn("Bearer " + token);
        
        Map<String, Object> claims = new HashMap<>();
        claims.put("sub", "user-123");
        claims.put("name", "Test User");
        
        JwtTokenValidator.ValidationResult validResult = 
            JwtTokenValidator.ValidationResult.success(claims);
        when(tokenValidator.validate(token)).thenReturn(validResult);
        when(identityResolver.resolveUserId(claims)).thenReturn("user-123");
        when(identityResolver.resolveUserName(claims)).thenReturn("Test User");
        
        doAnswer(invocation -> {
            assertNotNull(SseAuthenticationContext.get());
            assertEquals("user-123", SseAuthenticationContext.get().getUserId());
            assertEquals("Test User", SseAuthenticationContext.get().getUserName());
            return null;
        }).when(filterChain).doFilter(request, response);
        
        filter.doFilterInternal(request, response, filterChain);
        
        assertNull(SseAuthenticationContext.get());
    }
    
    @Test
    void testFilterUsesCustomHeader() throws Exception {
        properties.setHeaderName("X-Auth-Token");
        properties.setHeaderPrefix("Token ");
        filter = new JwtAuthenticationFilter(properties, tokenValidator, identityResolver);
        
        String token = "custom-token";
        when(request.getHeader("X-Auth-Token")).thenReturn("Token " + token);
        
        Map<String, Object> claims = new HashMap<>();
        claims.put("sub", "user-456");
        
        JwtTokenValidator.ValidationResult validResult = 
            JwtTokenValidator.ValidationResult.success(claims);
        when(tokenValidator.validate(token)).thenReturn(validResult);
        when(identityResolver.resolveUserId(claims)).thenReturn("user-456");
        
        filter.doFilterInternal(request, response, filterChain);
        
        verify(tokenValidator).validate(token);
        verify(filterChain).doFilter(request, response);
    }
}
