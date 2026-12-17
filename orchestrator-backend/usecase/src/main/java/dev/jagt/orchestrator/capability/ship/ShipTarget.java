package dev.jagt.orchestrator.capability.ship;

/**
 * {@code hasRequest} is asked of THAT repository: one of them can be a round behind after an
 * unfinished ship.
 */
public record ShipTarget(
    String project,
    String worktreePath,
    String targetBranch,
    boolean hasRequest,
    boolean hosted,
    boolean pushes) {}
