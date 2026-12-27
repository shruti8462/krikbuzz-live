package com.krikbuzz.app;

/** Carries a message to every app instance, each of which hands it to its own Hub. */
public interface Bus {
    void publish(String matchId, String json);
}
