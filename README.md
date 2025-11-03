# SSE JWT Spring Boot Starter

A Spring Boot Starter that provides pluggable JWT authentication for Server-Sent Events (SSE) and REST endpoints.

## Features

- 🔐 **JWT Token Validation** - Built-in support using Nimbus JOSE + JWT
- 🔌 **Pluggable Architecture** - Easy to customize with your own validators and resolvers
- ⚙️ **Configuration-Driven** - Simple YAML/properties-based setup
- 🔑 **Multiple Key Types** - Support for both HMAC secrets and RSA public keys
- 🎯 **Algorithm Control** - Restrict accepted JWT algorithms
- 🌐 **Flexible Headers** - Configurable header name and token prefix
- 📝 **User Context** - Easy access to authenticated user information

## Quick Start

### 1. Add Dependency

Add the starter to your project:

```xml
<dependency>
    <groupId>com.example.sse</groupId>
    <artifactId>sse-jwt-spring-boot-starter</artifactId>
    <version>1.0.0-SNAPSHOT</version>
</dependency>
```

### 2. Configure JWT

Add configuration to `application.yml`:

```yaml
sse:
  jwt:
    enabled: true
    secret: your-secret-key-at-least-256-bits
    user-id-claim: sub
    header-name: Authorization
    header-prefix: "Bearer "
```

### 3. Access Authenticated User

In your controllers:

```java
@RestController
public class SseController {
    
    @GetMapping("/api/stream")
    public SseEmitter stream() {
        SseAuthentication auth = SseAuthenticationContext.get();
        String userId = auth.getUserId();
        String userName = auth.getUserName();
        
        // Use user information...
        return createSseEmitter(userId);
    }
}
```

## Configuration Options

All configuration properties are under the `sse.jwt` prefix:

| Property | Type | Default | Description |
|----------|------|---------|-------------|
| `enabled` | boolean | `false` | Enable/disable JWT authentication |
| `secret` | string | - | Secret key for HMAC-based JWT (HS256, HS384, HS512) |
| `public-key` | string | - | Public key for RSA-based JWT (RS256, RS384, RS512) |
| `accepted-algorithms` | list | `[]` | List of accepted algorithms (empty = all accepted) |
| `user-id-claim` | string | `sub` | JWT claim name to extract user ID from |
| `header-name` | string | `Authorization` | HTTP header containing the JWT token |
| `header-prefix` | string | `Bearer ` | Prefix before the JWT token in header |

### Configuration Examples

#### HMAC Secret (HS256)

```yaml
sse:
  jwt:
    enabled: true
    secret: your-256-bit-secret-key
    accepted-algorithms:
      - HS256
```

#### RSA Public Key (RS256)

```yaml
sse:
  jwt:
    enabled: true
    public-key: |
      -----BEGIN PUBLIC KEY-----
      MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEA...
      -----END PUBLIC KEY-----
    accepted-algorithms:
      - RS256
```

#### Custom User ID Claim

```yaml
sse:
  jwt:
    enabled: true
    secret: your-secret-key
    user-id-claim: userId
```

#### Custom Header Configuration

```yaml
sse:
  jwt:
    enabled: true
    secret: your-secret-key
    header-name: X-Auth-Token
    header-prefix: "Token "
```

## Customization

### Custom Token Validator

Implement your own JWT validator:

```java
@Component
public class CustomJwtValidator implements JwtTokenValidator {
    
    @Override
    public ValidationResult validate(String token) {
        // Your custom validation logic
        Map<String, Object> claims = extractClaims(token);
        return ValidationResult.success(claims);
    }
}
```

The starter will automatically use your custom validator instead of the default.

### Custom User Identity Resolver

Customize how user information is extracted from JWT claims:

```java
@Component
public class CustomUserIdentityResolver implements UserIdentityResolver {
    
    @Override
    public String resolveUserId(Map<String, Object> claims) {
        // Custom logic to extract user ID
        return (String) claims.get("customUserId");
    }
    
    @Override
    public String resolveUserName(Map<String, Object> claims) {
        // Custom logic to extract user name
        String firstName = (String) claims.get("firstName");
        String lastName = (String) claims.get("lastName");
        return firstName + " " + lastName;
    }
}
```

## Architecture

### Core Components

1. **JwtTokenValidator** - Interface for JWT token validation
   - Default implementation: `NimbusJwtTokenValidator`
   
2. **UserIdentityResolver** - Interface for extracting user information from claims
   - Default implementation: `DefaultUserIdentityResolver`

3. **JwtAuthenticationFilter** - Servlet filter that:
   - Extracts JWT tokens from requests
   - Validates tokens using the configured validator
   - Populates the `SseAuthenticationContext`
   - Rejects unauthorized requests

4. **SseAuthenticationContext** - Thread-local context holding authentication info
   - Access via `SseAuthenticationContext.get()`

### Request Flow

```
HTTP Request
    ↓
JwtAuthenticationFilter
    ↓
Extract token from header
    ↓
JwtTokenValidator.validate()
    ↓
UserIdentityResolver.resolveUserId()
    ↓
Populate SseAuthenticationContext
    ↓
Continue to controller
    ↓
Clear context (finally block)
```

## Security Considerations

1. **Secret Key Length**: For HMAC algorithms, use at least 256 bits (32 characters)
2. **Algorithm Restriction**: Always specify `accepted-algorithms` in production
3. **Token Expiration**: Ensure JWT tokens include `exp` claim
4. **HTTPS Only**: Always use HTTPS in production environments
5. **Key Rotation**: Implement key rotation strategy for long-running applications

## Testing

The starter includes comprehensive tests covering:
- Token extraction from various header formats
- Validation success and failure scenarios
- Custom bean override functionality
- Integration tests with real Spring Boot context

Run tests:

```bash
mvn test
```

## Examples

### Example 1: SSE Stream with Authentication

```java
@RestController
@RequestMapping("/api/events")
public class EventStreamController {
    
    @GetMapping(produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamEvents() {
        SseAuthentication auth = SseAuthenticationContext.get();
        String userId = auth.getUserId();
        
        SseEmitter emitter = new SseEmitter(Long.MAX_VALUE);
        
        // Subscribe user to their personal event stream
        eventService.subscribe(userId, event -> {
            try {
                emitter.send(event);
            } catch (IOException e) {
                emitter.completeWithError(e);
            }
        });
        
        return emitter;
    }
}
```

### Example 2: Accessing JWT Claims

```java
@GetMapping("/api/user/profile")
public UserProfile getProfile() {
    SseAuthentication auth = SseAuthenticationContext.get();
    
    String userId = auth.getUserId();
    String userName = auth.getUserName();
    
    // Access additional claims
    String email = (String) auth.getClaim("email");
    List<String> roles = (List<String>) auth.getClaim("roles");
    
    return new UserProfile(userId, userName, email, roles);
}
```

## License

This project is licensed under the MIT License.

## Contributing

Contributions are welcome! Please feel free to submit a Pull Request.
