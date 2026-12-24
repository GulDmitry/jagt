package dev.jagt.orchestrator.adapter.herdr.events;

/** A herdr server answers for the session, started now or already running. */
public record HerdrServerUp(String session) {}
