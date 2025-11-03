# Documentation Index

Complete documentation for Spring Boot Real-Time Messaging Starter.

## 📚 Main Documentation

### [README.md](./README.md)
**Primary documentation covering:**
- Module overview and features
- Installation instructions (Gradle/Maven)
- Quick start guide
- Complete configuration reference (all properties)
- Advanced usage examples
- Message flow architecture with diagrams
- Operational considerations (Redis scaling, metrics, health checks)
- Performance tuning
- Security considerations
- Troubleshooting basics
- Bean override examples

**Start here for:** Installation, configuration, and general usage.

---

## 🔧 Operations & Maintenance

### [Operations Guide](./docs/OPERATIONS.md)
**Comprehensive operational documentation:**
- Deployment architectures (single instance, multi-instance, Kubernetes)
- Redis configuration for scale (Sentinel, Cluster)
- Capacity planning and sizing
- Monitoring and metrics (Prometheus, Grafana)
- Health checks and probes
- Performance tuning (JVM, application, Redis)
- Load balancer configuration
- Disaster recovery procedures
- Chaos engineering tests

**Use for:** Production deployment, scaling, monitoring setup.

### [Troubleshooting Guide](./docs/TROUBLESHOOTING.md)
**Diagnostic and resolution procedures:**
- Messages not delivered
- Connection issues
- Performance problems
- Redis connectivity issues
- Memory issues and leaks
- Authentication failures
- Debugging tools and techniques
- Load testing examples
- Common configuration mistakes

**Use for:** Diagnosing and fixing issues.

---

## 📖 API Reference

### [API Documentation Index](./docs/api/README.md)
**Complete API reference overview:**
- All interfaces summary
- Data classes reference
- Quick reference guide
- Configuration properties
- Best practices

**Start here for:** API overview and quick reference.

### Individual API Documents

#### [MessageService](./docs/api/MessageService.md)
**Primary interface for message sending**
- Send to specific users
- Broadcast to all users
- Send to roles
- Batch operations
- Connection status checks
- Usage examples in Kotlin and Java

#### [MessageStore](./docs/api/MessageStore.md)
**Interface for offline message persistence**
- Queue messages for offline users
- Retrieve queued messages
- Delivery tracking
- Custom implementation examples (Redis, Database, Hybrid)
- Capacity management

#### [MessageSerializer](./docs/api/MessageSerializer.md)
**Extension point for custom serialization**
- JSON (default)
- Protocol Buffers
- MessagePack
- Avro
- Compressed formats
- Encryption wrappers
- Implementation examples

#### [MessageAuthenticationProvider](./docs/api/MessageAuthenticationProvider.md)
**Extension point for authentication**
- JWT token validation
- API key authentication
- Session-based authentication
- OAuth2 integration
- Multi-provider configuration
- Best practices

#### [MessageInterceptor](./docs/api/MessageInterceptor.md)
**Extension point for message processing**
- Authorization checks
- Rate limiting
- Logging and auditing
- Content filtering
- Message transformation
- Tenant isolation
- Multiple implementation examples

---

## 💡 Examples

### [Examples Overview](./examples/README.md)
**Working code examples:**
- Kotlin application
- Java application
- Client-side examples (JavaScript, Java, Kotlin)
- Common use cases
- Testing procedures

### [Kotlin Application](./examples/kotlin-app/)
**Full-featured Kotlin example:**
- REST API for message sending
- Custom authentication provider
- Service layer patterns
- Comprehensive KDoc documentation
- Gradle build configuration

**Files:**
- `Application.kt` - Main entry point
- `MessageController.kt` - REST endpoints with full Javadoc
- `NotificationService.kt` - Business logic layer
- `CustomAuthenticationProvider.kt` - Authentication example
- `Notification.kt` - Data models
- `application.yml` - Complete configuration
- `build.gradle.kts` - Gradle dependencies

### [Java Application](./examples/java-app/)
**Complete Java example:**
- Maven-based project
- Async message processing
- Batch operations
- Full Javadoc documentation

**Files:**
- `Application.java` - Main entry point
- `NotificationController.java` - REST API with Javadoc
- `MessagingService.java` - Service layer
- `Message.java` - Data models with Javadoc
- `application.properties` - Configuration
- `pom.xml` - Maven dependencies

---

## 📋 Documentation Coverage Checklist

### ✅ Module Purpose
- [x] Overview in README
- [x] Feature list
- [x] Architecture diagrams
- [x] Use cases

### ✅ Installation
- [x] Gradle (Kotlin DSL)
- [x] Gradle (Groovy DSL)
- [x] Maven
- [x] Dependency coordinates
- [x] Quick start guide

### ✅ Configuration Reference
- [x] Complete property table in README
- [x] Core configuration
- [x] Redis configuration
- [x] Security configuration
- [x] Message processing configuration
- [x] Observability configuration
- [x] Example configurations

### ✅ Auto-Configuration
- [x] Enabling auto-configuration
- [x] Default beans
- [x] Conditional configuration
- [x] Override examples

### ✅ Customization Examples
- [x] Custom authentication (JWT, API key, Session)
- [x] Custom serialization (Protobuf, Avro, Compression, Encryption)
- [x] Manual endpoint configuration
- [x] Programmatic message sending
- [x] Message interceptors
- [x] Bean override patterns

### ✅ Sample Projects
- [x] Kotlin sample application
- [x] Java sample application
- [x] REST API examples
- [x] Client-side examples (JavaScript, Java, Kotlin)
- [x] Build configurations (Gradle, Maven)

### ✅ API Documentation (KDoc/Javadoc)
- [x] MessageService interface with KDoc
- [x] MessageStore interface with KDoc
- [x] MessageSerializer interface with KDoc
- [x] MessageAuthenticationProvider interface with KDoc
- [x] MessageInterceptor interface with KDoc
- [x] Data classes documentation
- [x] Usage examples for each interface
- [x] Implementation examples

### ✅ Operational Considerations
- [x] Scaling with Redis (Sentinel, Cluster)
- [x] Deployment architectures
- [x] Kubernetes configuration
- [x] Capacity planning
- [x] Performance tuning (JVM, application, Redis)
- [x] Load balancer configuration

### ✅ Metrics
- [x] Connection metrics
- [x] Message metrics
- [x] Performance metrics
- [x] Redis metrics
- [x] Prometheus queries
- [x] Grafana dashboard examples
- [x] Alerting rules

### ✅ Health Checks
- [x] Health check endpoints
- [x] Response format
- [x] Custom health indicators
- [x] Kubernetes probes

### ✅ Troubleshooting
- [x] Messages not delivered
- [x] Connection issues
- [x] Performance problems
- [x] Redis issues
- [x] Memory issues
- [x] Authentication failures
- [x] Debugging tools
- [x] Load testing examples
- [x] Common mistakes table

### ✅ Overriding Default Beans
- [x] MessageService override
- [x] MessageStore override
- [x] MessageSerializer override
- [x] Authentication provider override
- [x] Interceptor configuration
- [x] WebSocket configuration override

### ✅ Message Flows
- [x] Online message flow diagram
- [x] Offline message flow diagram
- [x] Sequence descriptions
- [x] Multi-instance coordination explanation

### ✅ Configuration Properties
- [x] All properties documented
- [x] Property tables with defaults
- [x] Type information
- [x] Description for each property
- [x] Example values
- [x] Related property groupings

---

## 🎯 Quick Navigation

**I want to...**

| Goal | Document | Section |
|------|----------|---------|
| Get started quickly | [README.md](./README.md) | Quick Start |
| Install the library | [README.md](./README.md) | Installation |
| Configure properties | [README.md](./README.md) | Configuration Reference |
| See code examples | [examples/](./examples/) | All examples |
| Implement authentication | [API: MessageAuthenticationProvider](./docs/api/MessageAuthenticationProvider.md) | Full guide |
| Customize serialization | [API: MessageSerializer](./docs/api/MessageSerializer.md) | Full guide |
| Send messages programmatically | [API: MessageService](./docs/api/MessageService.md) | Usage Examples |
| Deploy to production | [Operations Guide](./docs/OPERATIONS.md) | Deployment Architecture |
| Monitor the system | [Operations Guide](./docs/OPERATIONS.md) | Monitoring and Metrics |
| Troubleshoot issues | [Troubleshooting Guide](./docs/TROUBLESHOOTING.md) | Full guide |
| Scale with Redis | [Operations Guide](./docs/OPERATIONS.md) | Scaling with Redis |
| Override default beans | [README.md](./README.md) | Overriding Default Beans |
| Understand message flows | [README.md](./README.md) | Message Flow Architecture |
| Add interceptors | [API: MessageInterceptor](./docs/api/MessageInterceptor.md) | Implementation Examples |

---

## 📦 File Structure

```
spring-boot-realtime-messaging/
├── README.md                          # Main documentation
├── DOCUMENTATION_INDEX.md             # This file
├── .gitignore                         # Git ignore rules
│
├── docs/
│   ├── OPERATIONS.md                  # Operations guide
│   ├── TROUBLESHOOTING.md             # Troubleshooting guide
│   └── api/
│       ├── README.md                  # API overview
│       ├── MessageService.md          # MessageService API
│       ├── MessageStore.md            # MessageStore API
│       ├── MessageSerializer.md       # MessageSerializer API
│       ├── MessageAuthenticationProvider.md  # Authentication API
│       └── MessageInterceptor.md      # Interceptor API
│
└── examples/
    ├── README.md                      # Examples overview
    ├── kotlin-app/
    │   ├── README.md
    │   ├── build.gradle.kts
    │   └── src/main/
    │       ├── kotlin/com/example/demo/
    │       │   ├── Application.kt
    │       │   ├── controller/MessageController.kt
    │       │   ├── service/NotificationService.kt
    │       │   ├── security/CustomAuthenticationProvider.kt
    │       │   └── model/Notification.kt
    │       └── resources/application.yml
    │
    └── java-app/
        ├── README.md
        ├── pom.xml
        └── src/main/
            ├── java/com/example/demo/
            │   ├── Application.java
            │   ├── controller/NotificationController.java
            │   ├── service/MessagingService.java
            │   └── model/Message.java
            └── resources/application.properties
```

---

## 📝 Documentation Statistics

- **Total Documentation Files:** 16
- **Main Guides:** 3 (README, Operations, Troubleshooting)
- **API Documents:** 6 (5 interfaces + overview)
- **Example Applications:** 2 (Kotlin + Java)
- **Code Examples:** 20+ working examples
- **Configuration Properties Documented:** 30+
- **Architectural Diagrams:** 2 (online/offline flows)

---

## 🚀 Next Steps

1. **For New Users:** Start with [README.md](./README.md) Quick Start section
2. **For Developers:** Check [examples/](./examples/) for working code
3. **For DevOps:** Read [Operations Guide](./docs/OPERATIONS.md) for deployment
4. **For Troubleshooting:** Use [Troubleshooting Guide](./docs/TROUBLESHOOTING.md)
5. **For API Details:** Browse [API Documentation](./docs/api/)

---

## 📞 Support

- **Documentation:** You're reading it! 📖
- **Examples:** See the [examples/](./examples/) directory
- **Issues:** GitHub Issues (URL in main README)
- **Community:** Stack Overflow tag `spring-boot-realtime-messaging`

---

*Last Updated: 2025*  
*Documentation Version: 1.0.0*  
*Library Version: 1.0.0*
