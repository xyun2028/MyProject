package com.example.sse.jwt.integration;

import com.example.sse.jwt.context.SseAuthentication;
import com.example.sse.jwt.context.SseAuthenticationContext;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.util.Date;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = JwtAuthenticationIntegrationTest.TestApplication.class)
@AutoConfigureMockMvc
@TestPropertySource(properties = {
    "sse.jwt.enabled=true",
    "sse.jwt.secret=test-secret-key-must-be-at-least-256-bits-long-for-hs256",
    "sse.jwt.accepted-algorithms=HS256"
})
class JwtAuthenticationIntegrationTest {
    
    private static final String TEST_SECRET = "test-secret-key-must-be-at-least-256-bits-long-for-hs256";
    
    @Autowired
    private MockMvc mockMvc;
    
    @Test
    void testAuthenticatedRequest() throws Exception {
        String token = createValidToken("user-123", "John Doe");
        
        mockMvc.perform(get("/api/test")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(content().string("user-123"));
    }
    
    @Test
    void testRequestWithoutToken() throws Exception {
        mockMvc.perform(get("/api/test"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.error").value("Missing authentication token"));
    }
    
    @Test
    void testRequestWithInvalidToken() throws Exception {
        mockMvc.perform(get("/api/test")
                .header("Authorization", "Bearer invalid-token"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.error").exists());
    }
    
    @Test
    void testRequestWithExpiredToken() throws Exception {
        String token = createExpiredToken();
        
        mockMvc.perform(get("/api/test")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.error").value("JWT token has expired"));
    }
    
    @Test
    void testAuthenticationContextIsPopulated() throws Exception {
        String token = createValidToken("user-456", "Jane Doe");
        
        mockMvc.perform(get("/api/test-context")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.userId").value("user-456"))
            .andExpect(jsonPath("$.userName").value("Jane Doe"));
    }
    
    private String createValidToken(String userId, String name) throws Exception {
        JWTClaimsSet claimsSet = new JWTClaimsSet.Builder()
            .subject(userId)
            .claim("name", name)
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
            .subject("user-123")
            .expirationTime(new Date(System.currentTimeMillis() - 3600000))
            .build();
        
        SignedJWT signedJWT = new SignedJWT(
            new JWSHeader(JWSAlgorithm.HS256),
            claimsSet
        );
        
        signedJWT.sign(new MACSigner(TEST_SECRET));
        return signedJWT.serialize();
    }
    
    @SpringBootApplication
    static class TestApplication {
        public static void main(String[] args) {
            SpringApplication.run(TestApplication.class, args);
        }
    }
    
    @Configuration
    static class TestConfiguration {
        @Bean
        public TestController testController() {
            return new TestController();
        }
    }
    
    @RestController
    static class TestController {
        
        @GetMapping("/api/test")
        public String test() {
            SseAuthentication auth = SseAuthenticationContext.get();
            return auth != null ? auth.getUserId() : "anonymous";
        }
        
        @GetMapping("/api/test-context")
        public AuthResponse testContext() {
            SseAuthentication auth = SseAuthenticationContext.get();
            return new AuthResponse(
                auth.getUserId(),
                auth.getUserName()
            );
        }
    }
    
    static class AuthResponse {
        private final String userId;
        private final String userName;
        
        public AuthResponse(String userId, String userName) {
            this.userId = userId;
            this.userName = userName;
        }
        
        public String getUserId() {
            return userId;
        }
        
        public String getUserName() {
            return userName;
        }
    }
}
