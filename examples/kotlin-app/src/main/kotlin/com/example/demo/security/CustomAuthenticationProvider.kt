package com.example.demo.security

import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component

/**
 * Custom authentication provider for WebSocket connections.
 * 
 * This class demonstrates how to implement custom authentication logic
 * for the real-time messaging system. It integrates with the MessageAuthenticationProvider
 * interface from the starter library.
 * 
 * Common authentication strategies:
 * - JWT token validation
 * - API key verification
 * - Session-based authentication
 * - OAuth2 token introspection
 */
@Component
class CustomAuthenticationProvider {
    // Implement MessageAuthenticationProvider interface in actual usage
    // class CustomAuthenticationProvider : MessageAuthenticationProvider {
    
    private val logger = LoggerFactory.getLogger(CustomAuthenticationProvider::class.java)
    
    /**
     * Authenticate a user based on provided credentials.
     * 
     * This method is called when a WebSocket connection is established
     * with authentication credentials in the connection headers.
     * 
     * @param token The authentication token (e.g., JWT, API key)
     * @return MessagePrincipal if authentication succeeds, null otherwise
     */
    fun authenticate(token: String): MessagePrincipal? {
        logger.debug("Authenticating connection with token: ${token.take(10)}...")
        
        // Example: Parse JWT token
        if (token.startsWith("Bearer ")) {
            val jwt = token.removePrefix("Bearer ")
            return validateJwtToken(jwt)
        }
        
        // Example: Validate API key
        if (token.startsWith("ApiKey ")) {
            val apiKey = token.removePrefix("ApiKey ")
            return validateApiKey(apiKey)
        }
        
        // Example: Demo/development authentication
        if (token == "demo-token") {
            return MessagePrincipal(
                id = "demo-user",
                username = "demo",
                roles = setOf("USER"),
                attributes = mapOf(
                    "tenantId" to "demo-tenant",
                    "displayName" to "Demo User"
                )
            )
        }
        
        logger.warn("Authentication failed for token: ${token.take(10)}...")
        return null
    }
    
    /**
     * Validate a JWT token and extract user information.
     * 
     * In a real implementation, this would:
     * - Verify JWT signature
     * - Check expiration
     * - Extract claims
     * - Validate issuer and audience
     * 
     * @param jwt The JWT token
     * @return MessagePrincipal if valid, null otherwise
     */
    private fun validateJwtToken(jwt: String): MessagePrincipal? {
        logger.debug("Validating JWT token")
        
        try {
            // Example: Use a JWT library like jjwt
            // val claims = Jwts.parserBuilder()
            //     .setSigningKey(jwtSecret)
            //     .build()
            //     .parseClaimsJws(jwt)
            //     .body
            // 
            // return MessagePrincipal(
            //     id = claims.subject,
            //     username = claims["username"] as String,
            //     roles = (claims["roles"] as List<String>).toSet(),
            //     attributes = mapOf(
            //         "email" to claims["email"],
            //         "tenantId" to claims["tenantId"]
            //     )
            // )
            
            // Mock implementation for demo
            return MessagePrincipal(
                id = "jwt-user-123",
                username = "jwtuser",
                roles = setOf("USER", "PREMIUM"),
                attributes = mapOf(
                    "email" to "user@example.com",
                    "tenantId" to "tenant-123"
                )
            )
        } catch (e: Exception) {
            logger.error("JWT validation failed", e)
            return null
        }
    }
    
    /**
     * Validate an API key and return associated user.
     * 
     * In a real implementation, this would:
     * - Look up API key in database
     * - Check expiration and rate limits
     * - Load associated user and permissions
     * 
     * @param apiKey The API key
     * @return MessagePrincipal if valid, null otherwise
     */
    private fun validateApiKey(apiKey: String): MessagePrincipal? {
        logger.debug("Validating API key")
        
        // Example: Database lookup
        // val apiKeyRecord = apiKeyRepository.findByKey(apiKey) ?: return null
        // 
        // if (apiKeyRecord.isExpired() || apiKeyRecord.isRevoked()) {
        //     return null
        // }
        // 
        // return MessagePrincipal(
        //     id = apiKeyRecord.userId,
        //     username = apiKeyRecord.username,
        //     roles = apiKeyRecord.roles,
        //     attributes = mapOf(
        //         "apiKeyId" to apiKeyRecord.id,
        //         "scopes" to apiKeyRecord.scopes
        //     )
        // )
        
        // Mock implementation for demo
        return MessagePrincipal(
            id = "api-user-456",
            username = "apiuser",
            roles = setOf("SERVICE", "API"),
            attributes = mapOf(
                "apiKeyId" to "key-456",
                "scopes" to listOf("read", "write")
            )
        )
    }
    
    /**
     * Check if this provider supports a given authentication type.
     * 
     * @param authenticationType The authentication type (e.g., "Bearer", "ApiKey")
     * @return true if supported, false otherwise
     */
    fun supports(authenticationType: String): Boolean {
        return authenticationType in setOf("Bearer", "ApiKey")
    }
}

/**
 * Represents an authenticated user/principal in the messaging system.
 * 
 * This class contains the user's identity and authorization information
 * that can be used for message routing and access control.
 */
data class MessagePrincipal(
    /**
     * Unique user identifier
     */
    val id: String,
    
    /**
     * Username or display name
     */
    val username: String,
    
    /**
     * User roles for authorization
     */
    val roles: Set<String>,
    
    /**
     * Additional attributes (tenant ID, permissions, etc.)
     */
    val attributes: Map<String, Any> = emptyMap()
) {
    /**
     * Check if the user has a specific role.
     */
    fun hasRole(role: String): Boolean {
        return role in roles
    }
    
    /**
     * Check if the user has any of the specified roles.
     */
    fun hasAnyRole(vararg roles: String): Boolean {
        return roles.any { it in this.roles }
    }
    
    /**
     * Get a specific attribute value.
     */
    fun <T> getAttribute(key: String): T? {
        @Suppress("UNCHECKED_CAST")
        return attributes[key] as? T
    }
}
