package com.example.sse.jwt.auth;

import com.example.sse.jwt.config.SseJwtProperties;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSVerifier;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jwt.SignedJWT;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.security.KeyFactory;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.text.ParseException;
import java.util.Base64;
import java.util.Date;
import java.util.Map;

public class NimbusJwtTokenValidator implements JwtTokenValidator {
    
    private static final Logger logger = LoggerFactory.getLogger(NimbusJwtTokenValidator.class);
    
    private final SseJwtProperties properties;
    private final JWSVerifier verifier;
    
    public NimbusJwtTokenValidator(SseJwtProperties properties) {
        this.properties = properties;
        this.verifier = createVerifier(properties);
    }
    
    @Override
    public ValidationResult validate(String token) {
        try {
            SignedJWT signedJWT = SignedJWT.parse(token);
            
            if (!isAlgorithmAccepted(signedJWT.getHeader().getAlgorithm())) {
                return ValidationResult.failure("JWT algorithm not accepted: " + 
                    signedJWT.getHeader().getAlgorithm());
            }
            
            if (!signedJWT.verify(verifier)) {
                return ValidationResult.failure("JWT signature verification failed");
            }
            
            Date expirationTime = signedJWT.getJWTClaimsSet().getExpirationTime();
            if (expirationTime != null && expirationTime.before(new Date())) {
                return ValidationResult.failure("JWT token has expired");
            }
            
            Map<String, Object> claims = signedJWT.getJWTClaimsSet().getClaims();
            return ValidationResult.success(claims);
            
        } catch (ParseException e) {
            logger.debug("Failed to parse JWT token", e);
            return ValidationResult.failure("Invalid JWT token format");
        } catch (JOSEException e) {
            logger.debug("JWT verification error", e);
            return ValidationResult.failure("JWT verification error: " + e.getMessage());
        } catch (Exception e) {
            logger.error("Unexpected error during JWT validation", e);
            return ValidationResult.failure("Internal error during JWT validation");
        }
    }
    
    private boolean isAlgorithmAccepted(JWSAlgorithm algorithm) {
        if (properties.getAcceptedAlgorithms().isEmpty()) {
            return true;
        }
        return properties.getAcceptedAlgorithms().stream()
            .anyMatch(accepted -> accepted.equalsIgnoreCase(algorithm.getName()));
    }
    
    private JWSVerifier createVerifier(SseJwtProperties properties) {
        try {
            if (properties.getSecret() != null && !properties.getSecret().isEmpty()) {
                return new MACVerifier(properties.getSecret());
            } else if (properties.getPublicKey() != null && !properties.getPublicKey().isEmpty()) {
                String publicKeyPEM = properties.getPublicKey()
                    .replace("-----BEGIN PUBLIC KEY-----", "")
                    .replace("-----END PUBLIC KEY-----", "")
                    .replaceAll("\\s", "");
                
                byte[] encoded = Base64.getDecoder().decode(publicKeyPEM);
                KeyFactory keyFactory = KeyFactory.getInstance("RSA");
                X509EncodedKeySpec keySpec = new X509EncodedKeySpec(encoded);
                RSAPublicKey publicKey = (RSAPublicKey) keyFactory.generatePublic(keySpec);
                
                return new RSASSAVerifier(publicKey);
            } else {
                throw new IllegalArgumentException(
                    "Either jwt.secret or jwt.publicKey must be configured");
            }
        } catch (Exception e) {
            throw new IllegalStateException("Failed to create JWT verifier", e);
        }
    }
}
