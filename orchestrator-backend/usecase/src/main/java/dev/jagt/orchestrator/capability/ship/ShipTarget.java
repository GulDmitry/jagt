package dev.jagt.orchestrator.capability.ship;

/**
 * {@code hasRequest} is asked of THAT repository: one of them can be a round behind after an
 * unfinished ship; a merged request is none, so new work there opens a new one. {@code byJagt}:
 * jagt pushes the branch and opens the request, the session only commits.
 */
public record ShipTarget(
    String project,
    String worktreePath,
    String targetBranch,
    boolean hasRequest,
    boolean hosted,
    boolean pushes,
    boolean byJagt) {}
