# MessageAuthenticationProvider

Extension point for customizing WebSocket connection authentication.

## Package

`com.example.messaging.security`

## Description

`MessageAuthenticationProvider` is the primary extension point for implementing custom authentication logic for WebSocket connections. This interface allows you to integrate the messaging system with your existing authentication infrastructure, whether it's JWT tokens, API keys, session-based auth, or OAuth2.

## Interface Definition

```kotlin
package com.example.messaging.security

/**
 * Authentication provider for WebSocket connections.
 * 
 * Implement this interface to provide custom authentication logic for
 * real-time messaging connections. The authentication provider is called
 * when a new WebSocket connection is established with authentication
 * credentials in the connection headers.
 * 
 * Multiple providers can be registered. The first provider that returns
 * a non-null MessagePrincipal is used.
 * 
 * Common authentication strategies:
 * - JWT token validation
 * - API key verification
 * - Session cookie validation
 * - OAuth2 token introspection
 * - Custom token schemes
 * 
 * @see MessagePrincipal
 */
interface MessageAuthenticationProvider {
    
    /**
     * Authenticate a WebSocket connection using provided credentials.
     * 
     * This method is called when a client connects to the WebSocket endpoint
     * with authentication credentials. The credentials are typically extracted
     * from the connection headers (e.g., "Authorization" header).
     * 
     * Implementation should:
     * 1. Validate the credentials (token, API key, etc.)
     * 2. Extract user identity and roles
     * 3. Return a MessagePrincipal if authentication succeeds
     * 4. Return null if authentication fails or credentials are invalid
     * 
     * This method should not throw exceptions. Return null for failed authentication.
     * 
     * @param credentials The authentication credentials (e.g., JWT token, API key)
     * @return MessagePrincipal containing user identity and roles, or null if authentication fails
     * 
     * @sample jwtAuthenticationExample
     * @sample apiKeyAuthenticationExample
     */
    fun authenticate(credentials: String): MessagePrincipal?
    
    /**
     * Check if this provider supports a specific authentication type.
     * 
     * This method is used to route authentication requests to the appropriate
     * provider when multiple providers are registered. For example, you might
     * have one provider for JWT tokens and another for API keys.
     * 
     * The authentication type is typically extracted from the credentials format
     * (e.g., "Bearer" for JWT, "ApiKey" for API keys).
     * 
     * @param authenticationType The authentication type identifier
     * @return true if this provider can handle the given authentication type
     * 
     * @sample supportsExample
     */
    fun supports(authenticationType: String): Boolean
    
    /**
     * Optional: Perform additional validation after initial authentication.
     * 
     * This method is called after successful authentication to perform
     * additional checks like:
     * - Rate limiting
     * - IP whitelist validation
     * - Account status checks
     * - License validation
     * 
     * Default implementation returns true (no additional validation).
     * 
     * @param principal The authenticated principal
     * @param connectionMetadata Additional connection metadata (IP, user-agent, etc.)
     * @return true if validation passes, false to reject the connection
     */
    fun validateConnection(
        principal: MessagePrincipal,
        connectionMetadata: Map<String, String>
    ): Boolean = true
}

/**
 * Represents an authenticated user in the messaging system.
 * 
 * This class encapsulates user identity, roles, and additional attributes
 * that can be used for message routing and authorization.
 */
data class MessagePrincipal(
    /**
     * Unique user identifier. This is used for message routing and tracking.
     */
    val id: String,
    
    /**
     * Username or display name.
     */
    val username: String,
    
    /**
     * Set of roles assigned to the user.
     * Used for role-based message routing and authorization.
     */
    val roles: Set<String>,
    
    /**
     * Additional user attributes.
     * 
     * Common attributes:
     * - email: User's email address
     * - tenantId: Multi-tenant identifier
     * - permissions: List of specific permissions
     * - locale: User's preferred locale
     * - timezone: User's timezone
     */
    val attributes: Map<String, Any> = emptyMap()
) {
    /**
     * Check if the user has a specific role.
     */
    fun hasRole(role: String): Boolean = role in roles
    
    /**
     * Check if the user has any of the specified roles.
     */
    fun hasAnyRole(vararg roles: String): Boolean = roles.any { it in this.roles }
    
    /**
     * Check if the user has all of the specified roles.
     */
    fun hasAllRoles(vararg roles: String): Boolean = roles.all { it in this.roles }
    
    /**
     * Get a typed attribute value.
     * 
     * @param key The attribute key
     * @return The attribute value cast to type T, or null if not found
     */
    fun <T> getAttribute(key: String): T? {
        @Suppress("UNCHECKED_CAST")
        return attributes[key] as? T
    }
    
    /**
     * Get an attribute value with a default.
     * 
     * @param key The attribute key
     * @param default The default value if attribute not found
     * @return The attribute value or default
     */
    fun <T> getAttributeOrDefault(key: String, default: T): T {
        return getAttribute(key) ?: default
    }
}
```

## Implementation Examples

### JWT Authentication

```kotlin
import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import com.auth0.jwt.exceptions.JWTVerificationException
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component

/**
 * JWT-based authentication provider.
 * 
 * Validates JWT tokens and extracts user information from claims.
 */
@Component
class JwtAuthenticationProvider(
    @Value("\${jwt.secret}") private val jwtSecret: String,
    @Value("\${jwt.issuer}") private val jwtIssuer: String
) : MessageAuthenticationProvider {
    
    private val algorithm = Algorithm.HMAC256(jwtSecret)
    private val verifier = JWT.require(algorithm)
        .withIssuer(jwtIssuer)
        .build()
    
    override fun authenticate(credentials: String): MessagePrincipal? {
        if (!credentials.startsWith("Bearer ")) {
            return null
        }
        
        val token = credentials.removePrefix("Bearer ")
        
        return try {
            val decodedJWT = verifier.verify(token)
            
            MessagePrincipal(
                id = decodedJWT.subject,
                username = decodedJWT.getClaim("username").asString(),
                roles = decodedJWT.getClaim("roles")
                    .asList(String::class.java)
                    .toSet(),
                attributes = mapOf(
                    "email" to decodedJWT.getClaim("email").asString(),
                    "tenantId" to decodedJWT.getClaim("tenantId").asString(),
                    "tokenId" to decodedJWT.id
                )
            )
        } catch (e: JWTVerificationException) {
            logger.warn("JWT verification failed", e)
            null
        }
    }
    
    override fun supports(authenticationType: String): Boolean {
        return authenticationType == "Bearer"
    }
    
    override fun validateConnection(
        principal: MessagePrincipal,
        connectionMetadata: Map<String, String>
    ): Boolean {
        // Additional validation: check if user account is active
        val userId = principal.id
        return userRepository.isAccountActive(userId)
    }
}
```

### API Key Authentication

```kotlin
import org.springframework.stereotype.Component

/**
 * API key-based authentication provider.
 * 
 * Validates API keys against database and rate limits.
 */
@Component
class ApiKeyAuthenticationProvider(
    private val apiKeyRepository: ApiKeyRepository,
    private val rateLimiter: RateLimiter
) : MessageAuthenticationProvider {
    
    override fun authenticate(credentials: String): MessagePrincipal? {
        if (!credentials.startsWith("ApiKey ")) {
            return null
        }
        
        val apiKey = credentials.removePrefix("ApiKey ")
        
        // Look up API key in database
        val keyRecord = apiKeyRepository.findByKey(apiKey) 
            ?: return null
        
        // Check expiration
        if (keyRecord.isExpired()) {
            logger.warn("Expired API key used: ${keyRecord.id}")
            return null
        }
        
        // Check if revoked
        if (keyRecord.isRevoked()) {
            logger.warn("Revoked API key used: ${keyRecord.id}")
            return null
        }
        
        return MessagePrincipal(
            id = keyRecord.userId,
            username = keyRecord.name,
            roles = keyRecord.roles,
            attributes = mapOf(
                "apiKeyId" to keyRecord.id,
                "scopes" to keyRecord.scopes,
                "rateLimit" to keyRecord.rateLimit
            )
        )
    }
    
    override fun supports(authenticationType: String): Boolean {
        return authenticationType == "ApiKey"
    }
    
    override fun validateConnection(
        principal: MessagePrincipal,
        connectionMetadata: Map<String, String>
    ): Boolean {
        // Rate limiting based on API key
        val apiKeyId = principal.getAttribute<String>("apiKeyId") ?: return false
        val clientIp = connectionMetadata["remoteAddress"] ?: "unknown"
        
        return rateLimiter.allowConnection(apiKeyId, clientIp)
    }
}
```

### Session-Based Authentication

```kotlin
import org.springframework.session.Session
import org.springframework.session.SessionRepository
import org.springframework.stereotype.Component

/**
 * Session-based authentication provider.
 * 
 * Uses Spring Session for authentication.
 */
@Component
class SessionAuthenticationProvider(
    private val sessionRepository: SessionRepository<out Session>
) : MessageAuthenticationProvider {
    
    override fun authenticate(credentials: String): MessagePrincipal? {
        if (!credentials.startsWith("Session ")) {
            return null
        }
        
        val sessionId = credentials.removePrefix("Session ")
        
        val session = sessionRepository.findById(sessionId) 
            ?: return null
        
        // Check if session is expired
        if (session.isExpired) {
            return null
        }
        
        // Extract user from session
        val userId = session.getAttribute<String>("userId") ?: return null
        val username = session.getAttribute<String>("username") ?: return null
        val roles = session.getAttribute<Set<String>>("roles") ?: emptySet()
        
        return MessagePrincipal(
            id = userId,
            username = username,
            roles = roles,
            attributes = mapOf(
                "sessionId" to sessionId,
                "loginTime" to session.creationTime.toEpochMilli()
            )
        )
    }
    
    override fun supports(authenticationType: String): Boolean {
        return authenticationType == "Session"
    }
}
```

### Multi-Provider Configuration

```kotlin
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

/**
 * Configuration for multiple authentication providers.
 * 
 * The messaging system will try each provider in order until
 * one successfully authenticates the connection.
 */
@Configuration
class AuthenticationConfig {
    
    @Bean
    fun jwtAuthenticationProvider(): MessageAuthenticationProvider {
        return JwtAuthenticationProvider(jwtSecret, jwtIssuer)
    }
    
    @Bean
    fun apiKeyAuthenticationProvider(): MessageAuthenticationProvider {
        return ApiKeyAuthenticationProvider(apiKeyRepository, rateLimiter)
    }
    
    @Bean
    fun sessionAuthenticationProvider(): MessageAuthenticationProvider {
        return SessionAuthenticationProvider(sessionRepository)
    }
}
```

## Best Practices

1. **Security**
   - Always validate token signatures and expiration
   - Implement rate limiting to prevent abuse
   - Log authentication failures for security monitoring
   - Never log sensitive credentials

2. **Performance**
   - Cache validation results when appropriate
   - Use connection pooling for database lookups
   - Consider async validation for expensive operations
   - Implement circuit breakers for external authentication services

3. **Error Handling**
   - Return null for authentication failures (don't throw exceptions)
   - Provide meaningful log messages for troubleshooting
   - Distinguish between invalid credentials and system errors
   - Track authentication metrics

4. **Multi-Tenancy**
   - Include tenant ID in principal attributes
   - Implement tenant-level rate limiting
   - Isolate tenant data in message routing

## See Also

- [MessageService](./MessageService.md) - For sending authenticated messages
- [MessageInterceptor](./MessageInterceptor.md) - For authorization logic
- [Configuration Reference](../README.md#security-configuration) - Security configuration options
