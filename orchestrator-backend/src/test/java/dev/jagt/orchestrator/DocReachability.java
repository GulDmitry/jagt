package dev.jagt.orchestrator;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

final class DocReachability {

  private DocReachability() {}

  static List<String> unreachedFrom(Path entry, Path exemptions) {
    Set<Path> reached = reachableFrom(entry);
    List<String> exempt = exemptPaths(exemptions);
    return DocFiles.trackedFiles().stream()
        .filter(DocReachability::isInScope)
        .filter(file -> !reached.contains(Path.of("..", file).normalize()))
        .filter(file -> !exempt.contains(file))
        .toList();
  }

  private static Set<Path> reachableFrom(Path entry) {
    Set<Path> reached = new LinkedHashSet<>(List.of(entry));
    Deque<Path> queue = new ArrayDeque<>(reached);
    while (!queue.isEmpty()) {
      Path document = queue.remove();
      DocText.relativeLinkTargets(document).stream()
          .map(target -> document.resolveSibling(target).normalize())
          .filter(target -> target.toString().endsWith(".md") && Files.isRegularFile(target))
          .filter(reached::add)
          .forEach(queue::add);
    }
    return reached;
  }

  private static boolean isInScope(String trackedFile) {
    return trackedFile.endsWith(".md")
        && (trackedFile.startsWith("docs/")
            || trackedFile.startsWith("openspec/specs/")
            || List.of("ARCHITECTURE.md", "README.md", "CONTRIBUTING.md").contains(trackedFile));
  }

  private static List<String> exemptPaths(Path exemptions) {
    return DocFiles.read(exemptions)
        .lines()
        .filter(line -> !line.isBlank())
        .map(line -> line.substring(0, line.indexOf(':')))
        .toList();
  }
}
