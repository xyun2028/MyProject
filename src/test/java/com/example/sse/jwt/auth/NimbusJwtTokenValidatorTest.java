package com.example.sse.jwt.auth;

import com.example.sse.jwt.config.SseJwtProperties;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class NimbusJwtTokenValidatorTest {
    
    private static final String TEST_SECRET = "test-secret-key-must-be-at-least-256-bits-long-for-hs256";
    
    private SseJwtProperties properties;
    private NimbusJwtTokenValidator validator;
    
    @BeforeEach
    void setUp() {
        properties = new SseJwtProperties();
        properties.setSecret(TEST_SECRET);
        validator = new NimbusJwtTokenValidator(properties);
    }
    
    @Test
    void testValidateValidToken() throws Exception {
        String token = createValidToken();
        
        JwtTokenValidator.ValidationResult result = validator.validate(token);
        
        assertTrue(result.isValid());
        assertNotNull(result.getClaims());
        assertEquals("test-user", result.getClaims().get("sub"));
    }
    
    @Test
    void testValidateExpiredToken() throws Exception {
        String token = createExpiredToken();
        
        JwtTokenValidator.ValidationResult result = validator.validate(token);
        
        assertFalse(result.isValid());
        assertTrue(result.getErrorMessage().contains("expired"));
    }
    
    @Test
    void testValidateInvalidSignature() throws Exception {
        String token = createValidToken();
        String tamperedToken = token.substring(0, token.length() - 5) + "AAAAA";
        
        JwtTokenValidator.ValidationResult result = validator.validate(tamperedToken);
        
        assertFalse(result.isValid());
    }
    
    @Test
    void testValidateMalformedToken() {
        JwtTokenValidator.ValidationResult result = validator.validate("not-a-valid-jwt");
        
        assertFalse(result.isValid());
        assertTrue(result.getErrorMessage().contains("format"));
    }
    
    @Test
    void testValidateWithAcceptedAlgorithms() throws Exception {
        properties.setAcceptedAlgorithms(List.of("HS256"));
        validator = new NimbusJwtTokenValidator(properties);
        
        String token = createValidToken();
        JwtTokenValidator.ValidationResult result = validator.validate(token);
        
        assertTrue(result.isValid());
    }
    
    @Test
    void testValidateWithRejectedAlgorithm() throws Exception {
        properties.setAcceptedAlgorithms(List.of("RS256"));
        validator = new NimbusJwtTokenValidator(properties);
        
        String token = createValidToken();
        JwtTokenValidator.ValidationResult result = validator.validate(token);
        
        assertFalse(result.isValid());
        assertTrue(result.getErrorMessage().contains("algorithm not accepted"));
    }
    
    private String createValidToken() throws Exception {
        JWTClaimsSet claimsSet = new JWTClaimsSet.Builder()
            .subject("test-user")
            .claim("name", "Test User")
            .expirationTime(new Date(System.currentTimeMillis() + 3600000))
            .build();
        
        SignedJWT signedJWT = new SignedJWT(
            new JWSHeader(JWSAlgorithm.HS256),
            claimsSet
        );
        
        signedJWT.sign(new MACSigner(TEST_SECRET));
        return signedJWT.serialize();
    }
    
    private String createExpiredToken() throws Exception {
        JWTClaimsSet claimsSet = new JWTClaimsSet.Builder()
            .subject("test-user")
            .expirationTime(new Date(System.currentTimeMillis() - 3600000))
            .build();
        
        SignedJWT signedJWT = new SignedJWT(
            new JWSHeader(JWSAlgorithm.HS256),
            claimsSet
        );
        
        signedJWT.sign(new MACSigner(TEST_SECRET));
        return signedJWT.serialize();
    }
}
