package com.example.sse.autoconfigure

import com.example.sse.config.SseProperties
import org.junit.jupiter.api.Test
import org.springframework.boot.autoconfigure.AutoConfigurations
import org.springframework.boot.test.context.runner.ApplicationContextRunner
import org.assertj.core.api.Assertions.assertThat

class SseAutoConfigurationTest {

    private val contextRunner = ApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(SseAutoConfiguration::class.java))

    @Test
    fun `should load auto-configuration when enabled`() {
        contextRunner
            .withPropertyValues("sse.enabled=true")
            .run { context ->
                assertThat(context).hasSingleBean(SseAutoConfiguration::class.java)
                assertThat(context.containsBean("sseConfigurationPlaceholder")).isTrue()
            }
    }

    @Test
    fun `should not load auto-configuration when disabled`() {
        contextRunner
            .withPropertyValues("sse.enabled=false")
            .run { context ->
                assertThat(context).doesNotHaveBean(SseAutoConfiguration::class.java)
                assertThat(context.containsBean("sseConfigurationPlaceholder")).isFalse()
            }
    }

    @Test
    fun `should load with default properties`() {
        contextRunner
            .run { context ->
                assertThat(context).hasSingleBean(SseAutoConfiguration::class.java)
                assertThat(context).hasSingleBean(SseProperties::class.java)
                val properties = context.getBean(SseProperties::class.java)
                assertThat(properties.enabled).isTrue()
            }
    }
}
