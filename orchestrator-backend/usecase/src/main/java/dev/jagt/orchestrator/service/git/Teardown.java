package dev.jagt.orchestrator.service.git;

import dev.jagt.orchestrator.task.repo.ProjectConfig;
import java.time.Duration;
import java.util.List;

/**
 * A repository's command to run in a task's worktree before it is removed, with who it runs for.
 */
public record Teardown(String project, String task, List<String> command, Duration limit) {

  public static Teardown of(String project, String task, ProjectConfig config) {
    return new Teardown(
        project, task, config.setup().teardownCommand(), config.setupTimeoutOrDefault());
  }
}
