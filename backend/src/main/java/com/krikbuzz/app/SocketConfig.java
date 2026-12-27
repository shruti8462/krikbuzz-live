package com.krikbuzz.app;

import java.net.URI;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.util.UriComponentsBuilder;

/** /ws?matchId=<id>&since=<seq>. Reading is public; all writes go through authenticated REST calls. */
@Configuration
@EnableWebSocket
public class SocketConfig implements WebSocketConfigurer {
    private final Hub hub;

    public SocketConfig(Hub hub) { this.hub = hub; }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(new TextWebSocketHandler() {
            @Override
            public void afterConnectionEstablished(WebSocketSession session) throws Exception {
                URI uri = session.getUri();
                var params = UriComponentsBuilder.fromUri(uri).build().getQueryParams();
                String matchId = params.getFirst("matchId");
                Long since = null;
                try {
                    String raw = params.getFirst("since");
                    if (raw != null) since = Long.valueOf(raw);
                } catch (NumberFormatException e) {
                    session.close(CloseStatus.BAD_DATA);
                    return;
                }
                if (matchId == null || !Matches.ALL.containsKey(matchId)) {
                    session.close(CloseStatus.BAD_DATA);
                    return;
                }
                hub.join(matchId, session, since);
            }

            @Override
            protected void handleTextMessage(WebSocketSession session, TextMessage message) {
                if ("ping".equals(message.getPayload())) hub.reply(session, "{\"type\":\"pong\"}");
            }

            @Override
            public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
                hub.leave(session);
            }
        }, "/ws").setAllowedOriginPatterns("*");
    }
}
