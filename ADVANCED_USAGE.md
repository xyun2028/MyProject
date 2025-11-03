# Advanced Usage Guide

This guide covers advanced customization scenarios for the SSE JWT Spring Boot Starter.

## Table of Contents

1. [Custom JWT Validator](#custom-jwt-validator)
2. [Custom User Identity Resolver](#custom-user-identity-resolver)
3. [Multi-Tenant JWT Validation](#multi-tenant-jwt-validation)
4. [Caching JWT Validation Results](#caching-jwt-validation-results)
5. [Adding Custom Authentication Logic](#adding-custom-authentication-logic)
6. [Handling JWT Refresh Tokens](#handling-jwt-refresh-tokens)

## Custom JWT Validator

### Example: External JWT Validation Service

If you need to validate JWTs against an external service (e.g., Auth0, Keycloak):

```java
@Component
public class ExternalJwtValidator implements JwtTokenValidator {
    
    private final RestTemplate restTemplate;
    private final String validationEndpoint;
    
    public ExternalJwtValidator(RestTemplate restTemplate, 
                               @Value("${jwt.validation.endpoint}") String validationEndpoint) {
        this.restTemplate = restTemplate;
        this.validationEndpoint = validationEndpoint;
    }
    
    @Override
    public ValidationResult validate(String token) {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setBearerAuth(token);
            
            ResponseEntity<JwtValidationResponse> response = restTemplate.exchange(
                validationEndpoint,
                HttpMethod.GET,
                new HttpEntity<>(headers),
                JwtValidationResponse.class
            );
            
            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                return ValidationResult.success(response.getBody().getClaims());
            }
            
            return ValidationResult.failure("External validation failed");
            
        } catch (Exception e) {
            return ValidationResult.failure("Validation error: " + e.getMessage());
        }
    }
}
```

### Example: Database-Backed Token Blacklist

Reject tokens that have been invalidated:

```java
@Component
public class BlacklistAwareJwtValidator implements JwtTokenValidator {
    
    private final JwtTokenValidator delegate;
    private final TokenBlacklistRepository blacklistRepository;
    
    public BlacklistAwareJwtValidator(NimbusJwtTokenValidator delegate,
                                     TokenBlacklistRepository blacklistRepository) {
        this.delegate = delegate;
        this.blacklistRepository = blacklistRepository;
    }
    
    @Override
    public ValidationResult validate(String token) {
        if (blacklistRepository.isBlacklisted(token)) {
            return ValidationResult.failure("Token has been revoked");
        }
        
        return delegate.validate(token);
    }
}
```

## Custom User Identity Resolver

### Example: Composite User ID

Combine multiple claims to create a composite user ID:

```java
@Component
public class CompositeUserIdentityResolver implements UserIdentityResolver {
    
    @Override
    public String resolveUserId(Map<String, Object> claims) {
        String tenantId = (String) claims.get("tenantId");
        String userId = (String) claims.get("sub");
        
        if (tenantId == null || userId == null) {
            throw new IllegalStateException("Missing required claims");
        }
        
        return tenantId + ":" + userId;
    }
    
    @Override
    public String resolveUserName(Map<String, Object> claims) {
        String firstName = (String) claims.get("given_name");
        String lastName = (String) claims.get("family_name");
        
        if (firstName != null && lastName != null) {
            return firstName + " " + lastName;
        }
        
        return (String) claims.get("name");
    }
}
```

### Example: User Data Enrichment

Fetch additional user data from a database:

```java
@Component
public class EnrichedUserIdentityResolver implements UserIdentityResolver {
    
    private final UserRepository userRepository;
    
    public EnrichedUserIdentityResolver(UserRepository userRepository) {
        this.userRepository = userRepository;
    }
    
    @Override
    public String resolveUserId(Map<String, Object> claims) {
        String externalId = (String) claims.get("sub");
        
        User user = userRepository.findByExternalId(externalId)
            .orElseThrow(() -> new IllegalStateException("User not found"));
        
        claims.put("internalUserId", user.getId());
        claims.put("userRoles", user.getRoles());
        
        return user.getId().toString();
    }
}
```

## Multi-Tenant JWT Validation

Handle different JWT configurations per tenant:

```java
@Component
public class MultiTenantJwtValidator implements JwtTokenValidator {
    
    private final Map<String, JwtTokenValidator> validators = new ConcurrentHashMap<>();
    private final TenantConfigRepository tenantConfigRepository;
    
    public MultiTenantJwtValidator(TenantConfigRepository tenantConfigRepository) {
        this.tenantConfigRepository = tenantConfigRepository;
    }
    
    @Override
    public ValidationResult validate(String token) {
        try {
            String tenantId = extractTenantId(token);
            JwtTokenValidator validator = getValidatorForTenant(tenantId);
            return validator.validate(token);
            
        } catch (Exception e) {
            return ValidationResult.failure("Multi-tenant validation error: " + e.getMessage());
        }
    }
    
    private String extractTenantId(String token) throws ParseException {
        SignedJWT jwt = SignedJWT.parse(token);
        return (String) jwt.getJWTClaimsSet().getClaim("tenantId");
    }
    
    private JwtTokenValidator getValidatorForTenant(String tenantId) {
        return validators.computeIfAbsent(tenantId, id -> {
            TenantConfig config = tenantConfigRepository.findByTenantId(id);
            
            SseJwtProperties properties = new SseJwtProperties();
            properties.setSecret(config.getJwtSecret());
            properties.setAcceptedAlgorithms(config.getAcceptedAlgorithms());
            
            return new NimbusJwtTokenValidator(properties);
        });
    }
}
```

## Caching JWT Validation Results

Improve performance by caching validation results:

```java
@Component
public class CachedJwtValidator implements JwtTokenValidator {
    
    private final JwtTokenValidator delegate;
    private final Cache<String, ValidationResult> cache;
    
    public CachedJwtValidator(NimbusJwtTokenValidator delegate) {
        this.delegate = delegate;
        this.cache = Caffeine.newBuilder()
            .maximumSize(10_000)
            .expireAfterWrite(5, TimeUnit.MINUTES)
            .build();
    }
    
    @Override
    public ValidationResult validate(String token) {
        return cache.get(token, key -> delegate.validate(key));
    }
}
```

## Adding Custom Authentication Logic

### Example: IP Whitelist

Add IP-based access control:

```java
@Component
public class IpWhitelistFilter extends OncePerRequestFilter {
    
    private final Set<String> whitelistedIps;
    
    public IpWhitelistFilter(@Value("${security.whitelisted-ips}") List<String> ips) {
        this.whitelistedIps = new HashSet<>(ips);
    }
    
    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                   HttpServletResponse response,
                                   FilterChain filterChain) throws ServletException, IOException {
        
        SseAuthentication auth = SseAuthenticationContext.get();
        
        if (auth != null) {
            String clientIp = getClientIp(request);
            
            if (!whitelistedIps.contains(clientIp)) {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                response.getWriter().write("{\"error\": \"IP not whitelisted\"}");
                return;
            }
        }
        
        filterChain.doFilter(request, response);
    }
    
    private String getClientIp(HttpServletRequest request) {
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        if (xForwardedFor != null && !xForwardedFor.isEmpty()) {
            return xForwardedFor.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}

@Configuration
public class SecurityFilterConfig {
    
    @Bean
    public FilterRegistrationBean<IpWhitelistFilter> ipWhitelistFilter(IpWhitelistFilter filter) {
        FilterRegistrationBean<IpWhitelistFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 1);
        return registration;
    }
}
```

## Handling JWT Refresh Tokens

### Example: Automatic Token Refresh

Intercept requests with expiring tokens and refresh them:

```java
@Component
public class TokenRefreshInterceptor implements HandlerInterceptor {
    
    private final TokenRefreshService refreshService;
    
    public TokenRefreshInterceptor(TokenRefreshService refreshService) {
        this.refreshService = refreshService;
    }
    
    @Override
    public boolean preHandle(HttpServletRequest request, 
                           HttpServletResponse response, 
                           Object handler) throws Exception {
        
        SseAuthentication auth = SseAuthenticationContext.get();
        
        if (auth != null) {
            Date expiration = (Date) auth.getClaim("exp");
            
            if (expiration != null && isExpiringWithin(expiration, 5)) {
                String refreshToken = (String) auth.getClaim("refresh_token");
                
                if (refreshToken != null) {
                    String newToken = refreshService.refresh(refreshToken);
                    response.setHeader("X-New-Token", newToken);
                }
            }
        }
        
        return true;
    }
    
    private boolean isExpiringWithin(Date expiration, int minutes) {
        long expirationTime = expiration.getTime();
        long currentTime = System.currentTimeMillis();
        long minutesUntilExpiration = (expirationTime - currentTime) / (1000 * 60);
        
        return minutesUntilExpiration <= minutes;
    }
}
```

## Configuration Examples

### application.yml for Advanced Scenarios

```yaml
sse:
  jwt:
    enabled: true
    secret: ${JWT_SECRET}
    user-id-claim: sub
    accepted-algorithms:
      - HS256
      - HS384
      - HS512
    header-name: Authorization
    header-prefix: "Bearer "

# Custom properties for advanced features
security:
  whitelisted-ips:
    - 192.168.1.0/24
    - 10.0.0.0/8
  
jwt:
  validation:
    endpoint: https://auth-service.example.com/validate
    cache:
      enabled: true
      ttl-minutes: 5
      max-size: 10000

tenant:
  config:
    multi-tenant-enabled: true
    default-algorithm: HS256
```

## Testing Custom Implementations

Example test for custom validator:

```java
@SpringBootTest
class CustomJwtValidatorTest {
    
    @Autowired
    private JwtTokenValidator validator;
    
    @Test
    void testCustomValidatorIsUsed() {
        assertThat(validator).isInstanceOf(MyCustomValidator.class);
    }
    
    @Test
    void testCustomValidationLogic() {
        String token = createTestToken();
        
        ValidationResult result = validator.validate(token);
        
        assertTrue(result.isValid());
        assertEquals("expected-value", result.getClaims().get("custom-claim"));
    }
}
```

## Best Practices

1. **Performance**: Cache validation results when possible
2. **Security**: Always validate token expiration
3. **Logging**: Log authentication failures for security monitoring
4. **Error Handling**: Provide clear error messages without exposing sensitive information
5. **Testing**: Write comprehensive tests for custom implementations
6. **Documentation**: Document any custom claims or validation logic

## Troubleshooting

### Common Issues

1. **Bean Override Not Working**
   - Ensure your custom bean is annotated with `@Component` or defined in a `@Configuration` class
   - Check that the custom bean is in a package scanned by Spring Boot

2. **Validation Always Fails**
   - Verify the secret/public key configuration
   - Check that accepted algorithms match the token's algorithm
   - Ensure token hasn't expired

3. **SseAuthenticationContext Returns Null**
   - Verify JWT authentication is enabled (`sse.jwt.enabled=true`)
   - Check that the request includes a valid JWT token
   - Ensure you're accessing the context within the request thread

## Support

For more examples and support, please refer to the main [README.md](README.md) or open an issue on the project repository.
