package com.krikbuzz.app;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.redis.enabled", havingValue = "false", matchIfMissing = true)
public class LocalBus implements Bus {
    private final Hub hub;

    public LocalBus(Hub hub) { this.hub = hub; }

    @Override
    public void publish(String matchId, String json) { hub.deliver(matchId, json); }
}
