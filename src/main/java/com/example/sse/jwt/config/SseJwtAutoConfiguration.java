package com.example.sse.jwt.config;

import com.example.sse.jwt.auth.DefaultUserIdentityResolver;
import com.example.sse.jwt.auth.JwtTokenValidator;
import com.example.sse.jwt.auth.NimbusJwtTokenValidator;
import com.example.sse.jwt.auth.UserIdentityResolver;
import com.example.sse.jwt.filter.JwtAuthenticationFilter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.core.Ordered;

@AutoConfiguration
@EnableConfigurationProperties(SseJwtProperties.class)
@ConditionalOnProperty(prefix = "sse.jwt", name = "enabled", havingValue = "true")
public class SseJwtAutoConfiguration {
    
    private static final Logger logger = LoggerFactory.getLogger(SseJwtAutoConfiguration.class);
    
    @Bean
    @ConditionalOnMissingBean
    public JwtTokenValidator jwtTokenValidator(SseJwtProperties properties) {
        logger.info("Creating default NimbusJwtTokenValidator");
        return new NimbusJwtTokenValidator(properties);
    }
    
    @Bean
    @ConditionalOnMissingBean
    public UserIdentityResolver userIdentityResolver(SseJwtProperties properties) {
        logger.info("Creating default UserIdentityResolver");
        return new DefaultUserIdentityResolver(properties);
    }
    
    @Bean
    public FilterRegistrationBean<JwtAuthenticationFilter> jwtAuthenticationFilter(
            SseJwtProperties properties,
            JwtTokenValidator tokenValidator,
            UserIdentityResolver identityResolver) {
        logger.info("Registering JwtAuthenticationFilter");
        
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(
            properties, tokenValidator, identityResolver);
        
        FilterRegistrationBean<JwtAuthenticationFilter> registration = 
            new FilterRegistrationBean<>(filter);
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
        registration.addUrlPatterns("/*");
        
        return registration;
    }
}
