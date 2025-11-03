package com.example.sse.redis;

import com.redis.testcontainers.RedisContainer;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.testcontainers.utility.DockerImageName;

@TestConfiguration
public class RedisTestConfiguration {
    
    @Bean
    public RedisContainer redisContainer() {
        RedisContainer container = new RedisContainer(
            DockerImageName.parse("redis:7.2-alpine")
        ).withExposedPorts(6379);
        container.start();
        return container;
    }
}
