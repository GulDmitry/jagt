package dev.jagt.orchestrator.port.host.layout;

import dev.jagt.orchestrator.port.host.Layout;
import java.nio.file.Path;
import lombok.RequiredArgsConstructor;

/** Every path of one task: its folder, worktrees, plan baseline and ticket text. */
@RequiredArgsConstructor
public class TaskPaths {

  private final Layout layout;

  public Path task(String taskSlug) {
    return layout.tasks().resolve(taskSlug);
  }

  public Path worktrees(String taskSlug) {
    return task(taskSlug).resolve("worktrees");
  }

  public Path worktree(String taskSlug, String projectKey) {
    return worktrees(taskSlug).resolve(projectKey);
  }

  public Path deployWorktree(String taskSlug, String projectKey) {
    return worktrees(taskSlug).resolve(projectKey + "-deploy");
  }

  public Path revertWorktree(String taskSlug, String projectKey) {
    return worktrees(taskSlug).resolve(projectKey + "-revert");
  }

  /** Where an older version cut a project's worktrees, one folder per project. */
  public Path legacyWorktrees(String projectKey) {
    return layout.data().resolve("worktrees").resolve(projectKey);
  }

  public Path planBaseline(String taskSlug) {
    return task(taskSlug).resolve("plan-baseline.md");
  }

  public Path ticketText(String taskSlug) {
    return task(taskSlug).resolve("ticket-text.md");
  }
}
