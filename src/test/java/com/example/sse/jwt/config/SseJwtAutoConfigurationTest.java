package com.example.sse.jwt.config;

import com.example.sse.jwt.auth.JwtTokenValidator;
import com.example.sse.jwt.auth.NimbusJwtTokenValidator;
import com.example.sse.jwt.auth.UserIdentityResolver;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class SseJwtAutoConfigurationTest {
    
    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(SseJwtAutoConfiguration.class));
    
    @Test
    void testAutoConfigurationNotLoadedWhenDisabled() {
        contextRunner
            .withPropertyValues("sse.jwt.enabled=false")
            .run(context -> {
                assertThat(context).doesNotHaveBean(JwtTokenValidator.class);
                assertThat(context).doesNotHaveBean(UserIdentityResolver.class);
            });
    }
    
    @Test
    void testAutoConfigurationNotLoadedByDefault() {
        contextRunner
            .run(context -> {
                assertThat(context).doesNotHaveBean(JwtTokenValidator.class);
                assertThat(context).doesNotHaveBean(UserIdentityResolver.class);
            });
    }
    
    @Test
    void testAutoConfigurationLoadedWhenEnabled() {
        contextRunner
            .withPropertyValues(
                "sse.jwt.enabled=true",
                "sse.jwt.secret=test-secret-key-must-be-at-least-256-bits-long-for-hs256"
            )
            .run(context -> {
                assertThat(context).hasSingleBean(JwtTokenValidator.class);
                assertThat(context).hasSingleBean(UserIdentityResolver.class);
                assertThat(context).getBean(JwtTokenValidator.class)
                    .isInstanceOf(NimbusJwtTokenValidator.class);
            });
    }
    
    @Test
    void testCustomValidatorOverridesDefault() {
        contextRunner
            .withUserConfiguration(CustomValidatorConfiguration.class)
            .withPropertyValues(
                "sse.jwt.enabled=true",
                "sse.jwt.secret=test-secret-key-must-be-at-least-256-bits-long-for-hs256"
            )
            .run(context -> {
                assertThat(context).hasSingleBean(JwtTokenValidator.class);
                assertThat(context).getBean(JwtTokenValidator.class)
                    .isInstanceOf(CustomJwtTokenValidator.class);
            });
    }
    
    @Test
    void testCustomResolverOverridesDefault() {
        contextRunner
            .withUserConfiguration(CustomResolverConfiguration.class)
            .withPropertyValues(
                "sse.jwt.enabled=true",
                "sse.jwt.secret=test-secret-key-must-be-at-least-256-bits-long-for-hs256"
            )
            .run(context -> {
                assertThat(context).hasSingleBean(UserIdentityResolver.class);
                assertThat(context).getBean(UserIdentityResolver.class)
                    .isInstanceOf(CustomUserIdentityResolver.class);
            });
    }
    
    @Test
    void testPropertiesBinding() {
        contextRunner
            .withPropertyValues(
                "sse.jwt.enabled=true",
                "sse.jwt.secret=my-secret",
                "sse.jwt.user-id-claim=userId",
                "sse.jwt.header-name=X-Token",
                "sse.jwt.header-prefix=Custom ",
                "sse.jwt.accepted-algorithms=HS256,HS384"
            )
            .run(context -> {
                SseJwtProperties properties = context.getBean(SseJwtProperties.class);
                assertThat(properties.isEnabled()).isTrue();
                assertThat(properties.getSecret()).isEqualTo("my-secret");
                assertThat(properties.getUserIdClaim()).isEqualTo("userId");
                assertThat(properties.getHeaderName()).isEqualTo("X-Token");
                assertThat(properties.getHeaderPrefix()).isEqualTo("Custom ");
                assertThat(properties.getAcceptedAlgorithms()).containsExactly("HS256", "HS384");
            });
    }
    
    @Configuration
    static class CustomValidatorConfiguration {
        @Bean
        public JwtTokenValidator jwtTokenValidator() {
            return new CustomJwtTokenValidator();
        }
    }
    
    @Configuration
    static class CustomResolverConfiguration {
        @Bean
        public UserIdentityResolver userIdentityResolver() {
            return new CustomUserIdentityResolver();
        }
    }
    
    static class CustomJwtTokenValidator implements JwtTokenValidator {
        @Override
        public ValidationResult validate(String token) {
            return ValidationResult.success(Map.of("sub", "custom-user"));
        }
    }
    
    static class CustomUserIdentityResolver implements UserIdentityResolver {
        @Override
        public String resolveUserId(Map<String, Object> claims) {
            return "custom-resolved-id";
        }
    }
}
