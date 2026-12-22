package dev.jagt.orchestrator.flow;

import org.jspecify.annotations.Nullable;

/**
 * A move that took effect on a task: {@code at} is the time it was applied with, 0 where it had
 * none.
 */
public record AppliedMove(@Nullable String alias, TaskMove move, long at) {}
