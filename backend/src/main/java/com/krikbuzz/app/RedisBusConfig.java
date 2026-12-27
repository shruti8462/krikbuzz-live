package com.krikbuzz.app;

import java.nio.charset.StandardCharsets;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.listener.PatternTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;

/** G1: with REDIS_ENABLED=true every instance receives every message through Redis pub/sub. */
@Configuration
@ConditionalOnProperty(name = "app.redis.enabled", havingValue = "true")
public class RedisBusConfig {
    private static final String PREFIX = "match:";

    @Bean
    Bus redisBus(StringRedisTemplate redis) {
        return (matchId, json) -> redis.convertAndSend(PREFIX + matchId, json);
    }

    @Bean
    RedisMessageListenerContainer redisListener(RedisConnectionFactory factory, Hub hub) {
        RedisMessageListenerContainer container = new RedisMessageListenerContainer();
        container.setConnectionFactory(factory);
        // One thread for delivery keeps messages in the order Redis sent them.
        container.setTaskExecutor(java.util.concurrent.Executors.newSingleThreadExecutor());
        container.addMessageListener((message, pattern) -> hub.deliver(
                new String(message.getChannel(), StandardCharsets.UTF_8).substring(PREFIX.length()),
                new String(message.getBody(), StandardCharsets.UTF_8)), new PatternTopic(PREFIX + "*"));
        return container;
    }
}
