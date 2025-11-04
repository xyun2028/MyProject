# SSE Spring Boot Starter

A Spring Boot starter for Server-Sent Events (SSE) functionality with support for Redis, security, and metrics.

## Features

- Auto-configuration for SSE endpoints
- Redis integration for distributed SSE scenarios
- Spring Security integration
- Micrometer metrics support
- Kotlin coroutines support
- Configurable timeouts and heartbeats

## Requirements

- Java 21+
- Spring Boot 3.2.0+
- Kotlin 1.9.21+

## Usage

Add the dependency to your project:

```gradle
implementation("com.example:sse-spring-boot-starter:1.0.0-SNAPSHOT")
```

## Configuration

Configure the starter using application properties:

```yaml
sse:
  enabled: true
  timeout: 30m
  heartbeat-interval: 30s
  redis:
    enabled: false
    channel-prefix: sse
    key-expiration: 1h
  security:
    enabled: true
    authentication-required: true
  metrics:
    enabled: true
    prefix: sse
```

## Building

Build the project:

```bash
./gradlew build
```

Run tests:

```bash
./gradlew test
```

## Publishing

To publish to an internal Maven repository:

```bash
./gradlew publish -PinternalMavenRepo=https://repo.example.com/maven -PmavenUsername=user -PmavenPassword=pass
```

## License

Apache License 2.0
