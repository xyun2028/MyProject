package com.example.sse.jwt.auth;

import com.example.sse.jwt.config.SseJwtProperties;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.Test;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.util.Base64;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;

class RsaJwtTokenValidatorTest {
    
    @Test
    void testValidateWithRsaPublicKey() throws Exception {
        KeyPairGenerator keyGen = KeyPairGenerator.getInstance("RSA");
        keyGen.initialize(2048);
        KeyPair keyPair = keyGen.generateKeyPair();
        
        RSAPublicKey publicKey = (RSAPublicKey) keyPair.getPublic();
        RSAPrivateKey privateKey = (RSAPrivateKey) keyPair.getPrivate();
        
        String publicKeyPEM = "-----BEGIN PUBLIC KEY-----\n" +
            Base64.getEncoder().encodeToString(publicKey.getEncoded()) +
            "\n-----END PUBLIC KEY-----";
        
        SseJwtProperties properties = new SseJwtProperties();
        properties.setPublicKey(publicKeyPEM);
        
        NimbusJwtTokenValidator validator = new NimbusJwtTokenValidator(properties);
        
        String token = createRsaToken(privateKey);
        
        JwtTokenValidator.ValidationResult result = validator.validate(token);
        
        assertTrue(result.isValid());
        assertEquals("rsa-user", result.getClaims().get("sub"));
    }
    
    @Test
    void testValidateRsaTokenWithWrongKey() throws Exception {
        KeyPairGenerator keyGen = KeyPairGenerator.getInstance("RSA");
        keyGen.initialize(2048);
        
        KeyPair keyPair1 = keyGen.generateKeyPair();
        KeyPair keyPair2 = keyGen.generateKeyPair();
        
        RSAPublicKey publicKey1 = (RSAPublicKey) keyPair1.getPublic();
        RSAPrivateKey privateKey2 = (RSAPrivateKey) keyPair2.getPrivate();
        
        String publicKeyPEM = "-----BEGIN PUBLIC KEY-----\n" +
            Base64.getEncoder().encodeToString(publicKey1.getEncoded()) +
            "\n-----END PUBLIC KEY-----";
        
        SseJwtProperties properties = new SseJwtProperties();
        properties.setPublicKey(publicKeyPEM);
        
        NimbusJwtTokenValidator validator = new NimbusJwtTokenValidator(properties);
        
        String token = createRsaToken(privateKey2);
        
        JwtTokenValidator.ValidationResult result = validator.validate(token);
        
        assertFalse(result.isValid());
    }
    
    @Test
    void testValidatorRequiresSecretOrPublicKey() {
        SseJwtProperties properties = new SseJwtProperties();
        
        assertThrows(IllegalStateException.class, () -> {
            new NimbusJwtTokenValidator(properties);
        });
    }
    
    private String createRsaToken(RSAPrivateKey privateKey) throws Exception {
        JWTClaimsSet claimsSet = new JWTClaimsSet.Builder()
            .subject("rsa-user")
            .expirationTime(new Date(System.currentTimeMillis() + 3600000))
            .build();
        
        SignedJWT signedJWT = new SignedJWT(
            new JWSHeader(JWSAlgorithm.RS256),
            claimsSet
        );
        
        signedJWT.sign(new RSASSASigner(privateKey));
        return signedJWT.serialize();
    }
}
