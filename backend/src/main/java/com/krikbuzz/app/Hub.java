package com.krikbuzz.app;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.core.Ball;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

/**
 * The fans connected to THIS instance. Each has its own queue and sender, so one slow phone
 * cannot delay the others.
 */
@Component
public class Hub {
    private static final int MAX_QUEUE = 5000;

    private record Msg(long seq, String json) {}

    private static final class Client {
        final String matchId;
        final WebSocketSession session;
        final LinkedBlockingQueue<String> queue = new LinkedBlockingQueue<>();
        final AtomicBoolean sending = new AtomicBoolean();
        List<Msg> held = new ArrayList<>(); // live messages that arrive while the backlog loads
        long lastSeq;

        Client(String matchId, WebSocketSession session, long since) {
            this.matchId = matchId;
            this.session = session;
            this.lastSeq = since;
        }

        /** Ball messages carry seq > 0 and are never queued twice or out of order. */
        void offer(Msg m) {
            if (m.seq() > 0) {
                if (m.seq() <= lastSeq) return;
                lastSeq = m.seq();
            }
            queue.add(m.json());
        }
    }

    private final Map<String, Client> clients = new ConcurrentHashMap<>();
    private final ExecutorService senders = Executors.newVirtualThreadPerTaskExecutor();
    private final ObjectMapper mapper;
    private final Store store;

    public Hub(ObjectMapper mapper, Store store) {
        this.mapper = mapper;
        this.store = store;
    }

    public int viewers(String matchId) {
        return (int) clients.values().stream().filter(c -> c.matchId.equals(matchId)).count();
    }

    public String json(Object value) {
        try {
            return mapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    /** since = null means "live only"; otherwise every ball after `since` is sent first, in order. */
    public void join(String matchId, WebSocketSession session, Long since) {
        Client c = new Client(matchId, session, since == null ? 0 : since);
        clients.put(session.getId(), c); // register before reading, so nothing falls in the gap
        List<Ball> backlog = since == null ? List.of() : store.ballsSince(matchId, since);
        synchronized (c) {
            backlog.forEach(b -> c.offer(new Msg(b.seq(), json(b.toJson()))));
            c.held.forEach(c::offer);
            c.held = null;
        }
        drain(c);
    }

    public void leave(WebSocketSession session) { clients.remove(session.getId()); }

    public void reply(WebSocketSession session, String text) {
        Client c = clients.get(session.getId());
        if (c == null) return;
        c.queue.add(text);
        drain(c);
    }

    /** Delivers an already-serialised message to every local fan of the match. */
    public void deliver(String matchId, String json) {
        long seq = 0;
        try {
            JsonNode node = mapper.readTree(json);
            if ("ball".equals(node.path("type").asText())) seq = node.path("seq").asLong();
        } catch (JsonProcessingException e) {
            return;
        }
        Msg msg = new Msg(seq, json);
        for (Client c : clients.values()) {
            if (!c.matchId.equals(matchId)) continue;
            synchronized (c) {
                if (c.held != null) c.held.add(msg);
                else c.offer(msg);
            }
            if (c.queue.size() > MAX_QUEUE) drop(c);
            else drain(c);
        }
    }

    private void drain(Client c) {
        if (!c.sending.compareAndSet(false, true)) return;
        senders.execute(() -> {
            try {
                String next;
                while ((next = c.queue.poll()) != null) c.session.sendMessage(new TextMessage(next));
            } catch (IOException | IllegalStateException e) {
                drop(c);
                return;
            } finally {
                c.sending.set(false);
            }
            if (!c.queue.isEmpty()) drain(c);
        });
    }

    private void drop(Client c) {
        clients.remove(c.session.getId());
        try {
            c.session.close(CloseStatus.SESSION_NOT_RELIABLE);
        } catch (IOException ignored) {
            // already gone
        }
    }
}
