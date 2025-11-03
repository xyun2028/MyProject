package com.example.sse.redis.config;

import com.example.sse.redis.pubsub.DefaultRedisPubSubBridge;
import com.example.sse.redis.pubsub.RedisPubSubBridge;
import com.example.sse.redis.serialization.JacksonMessageSerializer;
import com.example.sse.redis.serialization.MessageSerializer;
import com.example.sse.redis.service.DefaultSseMessageService;
import com.example.sse.redis.service.SseMessageService;
import com.example.sse.redis.store.OfflineMessageStore;
import com.example.sse.redis.store.RedisOfflineMessageStore;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.lettuce.core.ClientOptions;
import io.lettuce.core.cluster.ClusterClientOptions;
import io.lettuce.core.cluster.ClusterTopologyRefreshOptions;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisClusterConfiguration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceClientConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.data.redis.serializer.RedisSerializer;

import java.net.URI;
import java.time.Duration;
import java.util.Arrays;

@Configuration
@ConditionalOnClass(RedisConnectionFactory.class)
@ConditionalOnProperty(prefix = "sse.redis", name = "enabled", havingValue = "true")
@EnableConfigurationProperties(RedisMessagingProperties.class)
public class RedisMessagingAutoConfiguration {
    private static final Logger logger = LoggerFactory.getLogger(RedisMessagingAutoConfiguration.class);

    @Bean
    @ConditionalOnMissingBean(name = "sseRedisConnectionFactory")
    public RedisConnectionFactory sseRedisConnectionFactory(RedisMessagingProperties properties) {
        LettuceClientConfiguration clientConfig = LettuceClientConfiguration.builder()
            .clientOptions(createClientOptions(properties))
            .build();

        if (properties.getCluster().isEnabled() && properties.getCluster().getNodes().length > 0) {
            RedisClusterConfiguration clusterConfig = new RedisClusterConfiguration(
                Arrays.asList(properties.getCluster().getNodes())
            );
            logger.info("Configuring Redis cluster with nodes: {}", 
                Arrays.toString(properties.getCluster().getNodes()));
            return new LettuceConnectionFactory(clusterConfig, clientConfig);
        } else if (properties.getUri() != null) {
            URI redisUri = URI.create(properties.getUri());
            RedisStandaloneConfiguration standaloneConfig = new RedisStandaloneConfiguration();
            standaloneConfig.setHostName(redisUri.getHost());
            standaloneConfig.setPort(redisUri.getPort() > 0 ? redisUri.getPort() : 6379);
            
            if (redisUri.getUserInfo() != null && redisUri.getUserInfo().contains(":")) {
                String password = redisUri.getUserInfo().split(":")[1];
                standaloneConfig.setPassword(password);
            }
            
            logger.info("Configuring standalone Redis at {}:{}", 
                standaloneConfig.getHostName(), standaloneConfig.getPort());
            return new LettuceConnectionFactory(standaloneConfig, clientConfig);
        } else {
            RedisStandaloneConfiguration standaloneConfig = new RedisStandaloneConfiguration();
            standaloneConfig.setHostName("localhost");
            standaloneConfig.setPort(6379);
            logger.info("Using default Redis configuration: localhost:6379");
            return new LettuceConnectionFactory(standaloneConfig, clientConfig);
        }
    }

    private ClientOptions createClientOptions(RedisMessagingProperties properties) {
        if (properties.getCluster().isEnabled()) {
            ClusterTopologyRefreshOptions topologyRefreshOptions = ClusterTopologyRefreshOptions.builder()
                .enablePeriodicRefresh(Duration.ofMinutes(10))
                .enableAllAdaptiveRefreshTriggers()
                .build();

            return ClusterClientOptions.builder()
                .topologyRefreshOptions(topologyRefreshOptions)
                .autoReconnect(true)
                .build();
        } else {
            return ClientOptions.builder()
                .autoReconnect(true)
                .build();
        }
    }

    @Bean
    @ConditionalOnMissingBean(name = "sseRedisTemplate")
    public RedisTemplate<String, byte[]> sseRedisTemplate(
            RedisConnectionFactory sseRedisConnectionFactory) {
        RedisTemplate<String, byte[]> template = new RedisTemplate<>();
        template.setConnectionFactory(sseRedisConnectionFactory);
        template.setKeySerializer(RedisSerializer.string());
        template.setValueSerializer(RedisSerializer.byteArray());
        template.setHashKeySerializer(RedisSerializer.string());
        template.setHashValueSerializer(RedisSerializer.byteArray());
        template.afterPropertiesSet();
        return template;
    }

    @Bean
    @ConditionalOnMissingBean
    public MessageSerializer messageSerializer(ObjectMapper objectMapper) {
        return new JacksonMessageSerializer(objectMapper);
    }

    @Bean
    @ConditionalOnMissingBean
    public OfflineMessageStore offlineMessageStore(
            RedisTemplate<String, byte[]> sseRedisTemplate,
            MessageSerializer messageSerializer,
            RedisMessagingProperties properties) {
        return new RedisOfflineMessageStore(
            sseRedisTemplate,
            messageSerializer,
            properties.getKeyPrefix(),
            properties.getMessaging().getTtl(),
            properties.getMessaging().getMaxMessagesPerUser()
        );
    }

    @Bean
    @ConditionalOnProperty(prefix = "sse.redis.pub-sub", name = "enabled", havingValue = "true")
    @ConditionalOnMissingBean
    public RedisMessageListenerContainer redisMessageListenerContainer(
            RedisConnectionFactory sseRedisConnectionFactory) {
        RedisMessageListenerContainer container = new RedisMessageListenerContainer();
        container.setConnectionFactory(sseRedisConnectionFactory);
        return container;
    }

    @Bean
    @ConditionalOnProperty(prefix = "sse.redis.pub-sub", name = "enabled", havingValue = "true")
    @ConditionalOnMissingBean
    public RedisPubSubBridge redisPubSubBridge(
            RedisTemplate<String, byte[]> sseRedisTemplate,
            RedisMessageListenerContainer redisMessageListenerContainer,
            MessageSerializer messageSerializer,
            RedisMessagingProperties properties) {
        DefaultRedisPubSubBridge bridge = new DefaultRedisPubSubBridge(
            sseRedisTemplate,
            redisMessageListenerContainer,
            messageSerializer,
            properties.getPubSub().getTopicName(),
            properties.getPubSub().getMaxRetries(),
            properties.getPubSub().getRetryBackoff()
        );
        bridge.start();
        return bridge;
    }

    @Bean
    @ConditionalOnProperty(prefix = "sse.redis.pub-sub", name = "enabled", havingValue = "true")
    @ConditionalOnMissingBean
    public SseMessageService sseMessageService(
            OfflineMessageStore offlineMessageStore,
            RedisPubSubBridge redisPubSubBridge,
            RedisMessagingProperties properties) {
        return new DefaultSseMessageService(
            offlineMessageStore,
            redisPubSubBridge,
            properties.getPubSub().isEnabled()
        );
    }

    @Bean
    @ConditionalOnProperty(prefix = "sse.redis.pub-sub", name = "enabled", havingValue = "false", matchIfMissing = true)
    @ConditionalOnMissingBean
    public SseMessageService sseMessageServiceWithoutPubSub(
            OfflineMessageStore offlineMessageStore) {
        return new DefaultSseMessageService(
            offlineMessageStore,
            null,
            false
        );
    }
}
