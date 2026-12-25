package dev.jagt.orchestrator.adapter.worktree.compose;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Which compose projects a worktree owns, by name and by the folder their files lie in. */
final class ComposeProjects {

  private static final JsonMapper MAPPER = new JsonMapper();

  private ComposeProjects() {}

  /**
   * {@code <repository>-<task>} of {@code .../<task>/worktrees/<repository>}, as compose allows.
   */
  static String name(Path worktree) {
    Path folder = worktree.toAbsolutePath().normalize();
    Path parent = folder.getParent();
    Path owner =
        parent != null && "worktrees".equals(String.valueOf(parent.getFileName()))
            ? parent.getParent()
            : parent;
    String task = owner == null ? "" : String.valueOf(owner.getFileName());
    return (folder.getFileName() + "-" + task)
        .toLowerCase(Locale.ROOT)
        .replaceAll("[^a-z0-9_-]+", "-")
        .replaceAll("^[^a-z0-9]+", "");
  }

  /** A directory already gone is matched by its plain absolute path. */
  static List<Path> roots(Path worktree) {
    Path absolute = worktree.toAbsolutePath().normalize();
    try {
      return List.of(worktree.toRealPath(), absolute);
    } catch (IOException _) {
      return List.of(absolute);
    }
  }

  /** A project belongs to the worktree when its first compose file does. */
  static List<String> under(String composeLsJson, List<Path> roots) {
    List<String> projects = new ArrayList<>();
    for (JsonNode project : MAPPER.readTree(composeLsJson)) {
      String first = project.path("ConfigFiles").asString("").split(",", 2)[0].trim();
      if (first.isEmpty()) {
        continue;
      }
      Path file = Path.of(first).toAbsolutePath().normalize();
      if (roots.stream().anyMatch(file::startsWith)) {
        projects.add(project.path("Name").asString(""));
      }
    }
    return projects;
  }
}
