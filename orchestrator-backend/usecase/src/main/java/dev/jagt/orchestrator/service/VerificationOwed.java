package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/** What a project owes a verification run: its command and its required checks. */
public final class VerificationOwed {

  private VerificationOwed() {}

  /**
   * A project the configuration no longer names runs nothing, rather than failing the report that
   * asks.
   */
  static List<String> command(@Nullable ProjectConfig project) {
    return project == null || project.verifyCommand() == null ? List.of() : project.verifyCommand();
  }

  /** Whether the project owes a verification run: it names a command or a required check. */
  static boolean owed(@Nullable ProjectConfig project) {
    return !command(project).isEmpty() || (project != null && !project.requiredChecks().isEmpty());
  }

  /** Whether the task owes a run: its plan carries probes, or a project of it owes one. */
  public static boolean owed(TaskState task, Map<String, ProjectConfig> projects) {
    return !task.gate().probes().isEmpty()
        || task.repos().stream().anyMatch(repo -> owed(projects.get(repo.project())));
  }
}
