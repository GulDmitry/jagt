package dev.jagt.orchestrator.service.git;

import java.nio.file.Path;

/** {@code name} is what {@code worktrees delete} takes. */
public record Orphan(String name, Path path, String projectKey, int secretFiles) {

  /** The task's own name, as its folder or its directory spells it. */
  String task() {
    int slash = name.indexOf('/');
    if (slash >= 0) {
      return name.substring(0, slash);
    }
    String suffix = "-" + projectKey;
    return name.endsWith(suffix) ? name.substring(0, name.length() - suffix.length()) : name;
  }

  /** A deploy or revert worktree is jagt's scaffolding: no project command ever ran in it. */
  boolean holdsTaskCheckout() {
    String directory = String.valueOf(path.getFileName());
    return !directory.endsWith("-deploy") && !directory.endsWith("-revert");
  }
}
