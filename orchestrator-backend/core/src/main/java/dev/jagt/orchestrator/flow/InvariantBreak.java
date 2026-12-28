package dev.jagt.orchestrator.flow;

import org.jspecify.annotations.Nullable;

/**
 * An invariant of the reducer's write that a chart step broke: {@code invariant} names it, {@code
 * move} the kind of move, {@code alias} the task, null until stored and {@code said} what was seen.
 */
public record InvariantBreak(String invariant, String move, @Nullable String alias, String said) {}
