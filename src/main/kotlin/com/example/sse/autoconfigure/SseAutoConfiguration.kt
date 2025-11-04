package com.example.sse.autoconfigure

import com.example.sse.config.SseProperties
import org.springframework.boot.autoconfigure.AutoConfiguration
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean

@AutoConfiguration
@ConditionalOnProperty(prefix = "sse", name = ["enabled"], havingValue = "true", matchIfMissing = true)
@EnableConfigurationProperties(SseProperties::class)
class SseAutoConfiguration {

    @Bean
    fun sseConfigurationPlaceholder(properties: SseProperties): String {
        return "SSE Auto-Configuration initialized with timeout: ${properties.timeout}"
    }
}
