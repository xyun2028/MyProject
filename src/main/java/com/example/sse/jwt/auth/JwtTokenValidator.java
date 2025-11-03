package com.example.sse.jwt.auth;

import java.util.Map;

public interface JwtTokenValidator {
    
    ValidationResult validate(String token);
    
    class ValidationResult {
        private final boolean valid;
        private final Map<String, Object> claims;
        private final String errorMessage;
        
        private ValidationResult(boolean valid, Map<String, Object> claims, String errorMessage) {
            this.valid = valid;
            this.claims = claims;
            this.errorMessage = errorMessage;
        }
        
        public static ValidationResult success(Map<String, Object> claims) {
            return new ValidationResult(true, claims, null);
        }
        
        public static ValidationResult failure(String errorMessage) {
            return new ValidationResult(false, null, errorMessage);
        }
        
        public boolean isValid() {
            return valid;
        }
        
        public Map<String, Object> getClaims() {
            return claims;
        }
        
        public String getErrorMessage() {
            return errorMessage;
        }
    }
}
