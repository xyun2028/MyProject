# MessageInterceptor

Extension point for intercepting message processing.

## Package

`com.example.messaging.interceptor`

## Description

`MessageInterceptor` provides hooks into the message processing pipeline, allowing you to implement cross-cutting concerns like authorization, logging, metrics, rate limiting, and message transformation.

## Interface Definition

```kotlin
package com.example.messaging.interceptor

/**
 * Interceptor for message processing pipeline.
 * 
 * Implement this interface to add custom logic before and after message processing.
 * Multiple interceptors can be registered and will be executed in order of their
 * Spring @Order annotation (or Ordered interface).
 * 
 * Common use cases:
 * - Authorization checks
 * - Request logging and auditing
 * - Rate limiting
 * - Message transformation
 * - Custom metrics collection
 * - Tenant isolation
 * - Content filtering
 * 
 * @see MessageContext
 */
interface MessageInterceptor {
    
    /**
     * Called before message processing.
     * 
     * This method is invoked before a message is sent to its destination.
     * Return false to block the message from being sent.
     * 
     * Use cases:
     * - Authorization: Check if sender has permission
     * - Rate limiting: Enforce message rate limits
     * - Validation: Verify message content
     * - Logging: Record message attempts
     * 
     * @param context The message context containing message details and metadata
     * @return true to allow message processing, false to block it
     * @throws MessageInterceptorException to block with error details
     * 
     * @sample preHandleExample
     */
    fun preHandle(context: MessageContext): Boolean
    
    /**
     * Called after successful message processing.
     * 
     * This method is invoked after a message has been successfully processed
     * (either delivered or queued). Use for post-processing tasks.
     * 
     * Use cases:
     * - Logging: Record successful delivery
     * - Metrics: Track delivery statistics
     * - Notifications: Trigger follow-up actions
     * - Cleanup: Release resources
     * 
     * @param context The message context
     * @param result The result of message processing
     * 
     * @sample postHandleExample
     */
    fun postHandle(context: MessageContext, result: MessageResult)
    
    /**
     * Called after message processing fails.
     * 
     * This method is invoked when message processing throws an exception.
     * Use for error handling and recovery.
     * 
     * Use cases:
     * - Error logging
     * - Alerting
     * - Dead letter queue
     * - Retry logic
     * 
     * @param context The message context
     * @param exception The exception that occurred
     * 
     * @sample afterCompletionExample
     */
    fun afterCompletion(context: MessageContext, exception: Exception?)
}

/**
 * Context object containing message information and metadata.
 */
data class MessageContext(
    /**
     * Unique message identifier.
     */
    val messageId: String,
    
    /**
     * Target user ID (null for broadcasts).
     */
    val userId: String?,
    
    /**
     * Message destination.
     */
    val destination: String,
    
    /**
     * Message payload (before serialization).
     */
    val payload: Any,
    
    /**
     * Message options.
     */
    val options: MessageOptions,
    
    /**
     * Authenticated principal (sender).
     */
    val principal: MessagePrincipal?,
    
    /**
     * Additional attributes that can be set by interceptors.
     */
    val attributes: MutableMap<String, Any> = mutableMapOf(),
    
    /**
     * Timestamp when message was created.
     */
    val timestamp: Long = System.currentTimeMillis()
) {
    /**
     * Set an attribute in the context.
     */
    fun setAttribute(key: String, value: Any) {
        attributes[key] = value
    }
    
    /**
     * Get an attribute from the context.
     */
    fun <T> getAttribute(key: String): T? {
        @Suppress("UNCHECKED_CAST")
        return attributes[key] as? T
    }
    
    /**
     * Check if user is the sender.
     */
    fun isSender(): Boolean = principal?.id == userId
}

/**
 * Exception thrown by interceptors to block message processing.
 */
class MessageInterceptorException(
    message: String,
    cause: Throwable? = null
) : RuntimeException(message, cause)
```

## Implementation Examples

### Authorization Interceptor

```kotlin
import org.springframework.core.annotation.Order
import org.springframework.stereotype.Component

/**
 * Authorization interceptor for destination-level access control.
 */
@Component
@Order(1)  // Execute first
class AuthorizationInterceptor : MessageInterceptor {
    
    override fun preHandle(context: MessageContext): Boolean {
        val principal = context.principal 
            ?: throw MessageInterceptorException("Authentication required")
        
        // Check destination permissions
        return when {
            // Admin destinations require ADMIN role
            context.destination.startsWith("/admin/") -> {
                if (!principal.hasRole("ADMIN")) {
                    logger.warn("Access denied to ${context.destination} for user ${principal.id}")
                    throw MessageInterceptorException("Admin access required")
                }
                true
            }
            
            // User destinations require matching user ID
            context.destination.startsWith("/user/") -> {
                val targetUserId = context.userId
                if (targetUserId != null && targetUserId != principal.id) {
                    // Check if sender has permission to send to other users
                    if (!principal.hasAnyRole("ADMIN", "MODERATOR")) {
                        throw MessageInterceptorException("Cannot send to other users")
                    }
                }
                true
            }
            
            // Public destinations allowed for authenticated users
            context.destination.startsWith("/topic/") -> true
            
            else -> {
                logger.warn("Unknown destination: ${context.destination}")
                false
            }
        }
    }
    
    override fun postHandle(context: MessageContext, result: MessageResult) {
        // Log successful authorized delivery
        logger.debug("Authorized delivery: ${context.messageId}")
    }
    
    override fun afterCompletion(context: MessageContext, exception: Exception?) {
        if (exception != null) {
            logger.error("Authorization error for message ${context.messageId}", exception)
        }
    }
}
```

### Rate Limiting Interceptor

```kotlin
import io.github.bucket4j.Bandwidth
import io.github.bucket4j.Bucket
import io.github.bucket4j.Refill
import java.time.Duration
import java.util.concurrent.ConcurrentHashMap

/**
 * Rate limiting interceptor using token bucket algorithm.
 */
@Component
@Order(2)
class RateLimitingInterceptor : MessageInterceptor {
    
    private val buckets = ConcurrentHashMap<String, Bucket>()
    
    // 100 messages per minute per user
    private val bandwidth = Bandwidth.classic(
        100,
        Refill.intervally(100, Duration.ofMinutes(1))
    )
    
    override fun preHandle(context: MessageContext): Boolean {
        val userId = context.principal?.id 
            ?: return true  // No rate limit for unauthenticated
        
        val bucket = buckets.computeIfAbsent(userId) {
            Bucket.builder()
                .addLimit(bandwidth)
                .build()
        }
        
        if (!bucket.tryConsume(1)) {
            logger.warn("Rate limit exceeded for user: $userId")
            throw MessageInterceptorException("Rate limit exceeded. Please slow down.")
        }
        
        return true
    }
    
    override fun postHandle(context: MessageContext, result: MessageResult) {
        // Record metrics
        metricsRegistry.counter("messaging.rate_limit.checked").increment()
    }
    
    override fun afterCompletion(context: MessageContext, exception: Exception?) {
        // Cleanup if needed
    }
}
```

### Logging and Audit Interceptor

```kotlin
/**
 * Comprehensive logging and audit interceptor.
 */
@Component
@Order(3)
class AuditInterceptor(
    private val auditRepository: AuditRepository
) : MessageInterceptor {
    
    override fun preHandle(context: MessageContext): Boolean {
        logger.info(
            "Message sending: id={}, from={}, to={}, destination={}",
            context.messageId,
            context.principal?.id,
            context.userId,
            context.destination
        )
        
        // Store start time for duration calculation
        context.setAttribute("startTime", System.currentTimeMillis())
        
        return true
    }
    
    override fun postHandle(context: MessageContext, result: MessageResult) {
        val startTime = context.getAttribute<Long>("startTime") ?: context.timestamp
        val duration = System.currentTimeMillis() - startTime
        
        logger.info(
            "Message delivered: id={}, duration={}ms, immediate={}, recipients={}",
            context.messageId,
            duration,
            result.deliveredImmediately,
            result.recipientCount
        )
        
        // Save to audit log
        auditRepository.save(AuditEntry(
            messageId = context.messageId,
            senderId = context.principal?.id,
            recipientId = context.userId,
            destination = context.destination,
            success = result.success,
            duration = duration,
            timestamp = context.timestamp
        ))
        
        // Record metrics
        metricsRegistry.timer("messaging.delivery.duration")
            .record(duration, TimeUnit.MILLISECONDS)
    }
    
    override fun afterCompletion(context: MessageContext, exception: Exception?) {
        if (exception != null) {
            logger.error(
                "Message failed: id={}, error={}",
                context.messageId,
                exception.message,
                exception
            )
            
            auditRepository.save(AuditEntry(
                messageId = context.messageId,
                senderId = context.principal?.id,
                recipientId = context.userId,
                destination = context.destination,
                success = false,
                error = exception.message,
                timestamp = context.timestamp
            ))
        }
    }
}
```

### Content Filtering Interceptor

```kotlin
/**
 * Content filtering interceptor for moderation.
 */
@Component
@Order(4)
class ContentFilterInterceptor(
    private val profanityFilter: ProfanityFilter,
    private val spamDetector: SpamDetector
) : MessageInterceptor {
    
    override fun preHandle(context: MessageContext): Boolean {
        val payload = context.payload
        
        // Extract text content
        val textContent = when (payload) {
            is String -> payload
            is Map<*, *> -> payload["message"]?.toString() ?: ""
            else -> payload.toString()
        }
        
        // Check for profanity
        if (profanityFilter.containsProfanity(textContent)) {
            logger.warn("Blocked message with profanity from user: ${context.principal?.id}")
            throw MessageInterceptorException("Message contains inappropriate content")
        }
        
        // Check for spam
        if (spamDetector.isSpam(textContent)) {
            logger.warn("Blocked spam message from user: ${context.principal?.id}")
            throw MessageInterceptorException("Message flagged as spam")
        }
        
        return true
    }
    
    override fun postHandle(context: MessageContext, result: MessageResult) {}
    
    override fun afterCompletion(context: MessageContext, exception: Exception?) {}
}
```

### Multi-Tenant Isolation Interceptor

```kotlin
/**
 * Ensures messages don't cross tenant boundaries.
 */
@Component
@Order(5)
class TenantIsolationInterceptor : MessageInterceptor {
    
    override fun preHandle(context: MessageContext): Boolean {
        val senderTenantId = context.principal?.getAttribute<String>("tenantId")
            ?: throw MessageInterceptorException("Tenant ID required")
        
        // Add tenant ID to context for validation
        context.setAttribute("senderTenantId", senderTenantId)
        
        // For user-specific messages, verify tenant match
        if (context.userId != null) {
            val recipientTenantId = getUserTenantId(context.userId)
            
            if (senderTenantId != recipientTenantId) {
                logger.warn(
                    "Tenant isolation violation: sender=$senderTenantId, recipient=$recipientTenantId"
                )
                throw MessageInterceptorException("Cross-tenant messaging not allowed")
            }
        }
        
        // Add tenant prefix to destination
        val tenantDestination = "/tenant/$senderTenantId${context.destination}"
        context.setAttribute("originalDestination", context.destination)
        context.setAttribute("tenantDestination", tenantDestination)
        
        return true
    }
    
    override fun postHandle(context: MessageContext, result: MessageResult) {
        logger.debug("Tenant-isolated delivery: ${context.getAttribute<String>("senderTenantId")}")
    }
    
    override fun afterCompletion(context: MessageContext, exception: Exception?) {}
    
    private fun getUserTenantId(userId: String): String {
        // Look up user's tenant ID from database/cache
        return userService.getTenantId(userId)
    }
}
```

### Message Transformation Interceptor

```kotlin
/**
 * Transforms messages before delivery.
 */
@Component
@Order(6)
class TransformationInterceptor(
    private val translator: TranslationService
) : MessageInterceptor {
    
    override fun preHandle(context: MessageContext): Boolean {
        // Get recipient's locale
        val recipientLocale = if (context.userId != null) {
            getUserLocale(context.userId!!)
        } else {
            Locale.getDefault()
        }
        
        // Transform payload if it's translatable
        if (context.payload is Map<*, *>) {
            @Suppress("UNCHECKED_CAST")
            val payload = context.payload as MutableMap<String, Any>
            
            // Translate message content
            payload["message"]?.toString()?.let { message ->
                val translated = translator.translate(message, recipientLocale)
                payload["message"] = translated
            }
            
            // Add locale metadata
            payload["locale"] = recipientLocale.toString()
        }
        
        return true
    }
    
    override fun postHandle(context: MessageContext, result: MessageResult) {}
    
    override fun afterCompletion(context: MessageContext, exception: Exception?) {}
}
```

## Configuration

```kotlin
import org.springframework.context.annotation.Configuration

@Configuration
class InterceptorConfig {
    
    @Bean
    fun authorizationInterceptor(): MessageInterceptor {
        return AuthorizationInterceptor()
    }
    
    @Bean
    fun rateLimitingInterceptor(): MessageInterceptor {
        return RateLimitingInterceptor()
    }
    
    @Bean
    fun auditInterceptor(auditRepository: AuditRepository): MessageInterceptor {
        return AuditInterceptor(auditRepository)
    }
    
    // Interceptors are automatically registered and executed in @Order
}
```

## Best Practices

1. **Performance**
   - Keep interceptors lightweight
   - Use async processing for expensive operations
   - Cache frequently accessed data
   - Use appropriate @Order for execution sequence

2. **Error Handling**
   - Throw MessageInterceptorException for validation errors
   - Log all blocking decisions
   - Provide clear error messages
   - Handle exceptions in afterCompletion

3. **Security**
   - Always validate in preHandle
   - Don't trust client data
   - Log security events
   - Implement defense in depth

4. **Testing**
   - Test interceptors in isolation
   - Verify order of execution
   - Test error conditions
   - Mock expensive dependencies

## See Also

- [MessageService](./MessageService.md) - For message sending
- [MessageAuthenticationProvider](./MessageAuthenticationProvider.md) - For authentication
- [Configuration Reference](../README.md#advanced-usage) - Interceptor configuration
