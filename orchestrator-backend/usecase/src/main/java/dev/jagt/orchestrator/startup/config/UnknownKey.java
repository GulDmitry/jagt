package dev.jagt.orchestrator.startup.config;

import org.jspecify.annotations.Nullable;

/** A written key no record reads, and the known key beside it that it most likely meant. */
public record UnknownKey(String path, @Nullable String nearest) {}
