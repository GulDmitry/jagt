package dev.jagt.orchestrator.adapter.agent.role;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** The rule files Claude loads from the folders above a worktree. */
public final class AncestorRuleFiles {

  private static final List<String> NAMES = List.of("CLAUDE.md", "CLAUDE.local.md", "AGENTS.md");

  private AncestorRuleFiles() {}

  public static List<Path> above(Path worktree) {
    List<Path> found = new ArrayList<>();
    Path folder = worktree.toAbsolutePath().normalize().getParent();
    while (folder != null) {
      for (String name : NAMES) {
        Path file = folder.resolve(name);
        if (Files.isRegularFile(file)) {
          found.add(file);
        }
      }
      folder = folder.getParent();
    }
    return found;
  }
}
