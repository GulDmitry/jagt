package dev.jagt.orchestrator.job.refine.change;

import java.util.List;

/**
 * The command run on a past commit with {@code {test}} replaced by the test's name, each of its
 * words one argument; it ends past {@code timeoutMinutes}.
 */
public record Replay(List<String> command, int timeoutMinutes) {}
