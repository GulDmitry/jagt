package dev.jagt.orchestrator.service.git;

import java.nio.file.Path;

/** {@code name} is what {@code worktrees delete} takes. */
public record Orphan(String name, Path path, String projectKey, int secretFiles) {}
