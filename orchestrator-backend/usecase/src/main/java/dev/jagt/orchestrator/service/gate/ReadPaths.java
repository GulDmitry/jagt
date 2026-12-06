package dev.jagt.orchestrator.service.gate;

import dev.jagt.orchestrator.service.gate.ReadScopes.ReadScope;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

/** Where a read's path may lead: inside the scope's roots, judged where a link really goes. */
final class ReadPaths {

  private static final List<String> PATH_KEYS = List.of("file_path", "path");

  static final Pattern PARENT = Pattern.compile("(^|/)\\.\\.(/|$)");

  /** A brace builds a parent out of pieces no single one of which is {@code ..}. */
  private static final Pattern GLOB_ESCAPE = Pattern.compile("[{}]|\\.\\.");

  private ReadPaths() {}

  /**
   * A search naming no path searches where the call runs; a glob's own pattern may name a
   * directory.
   */
  static Optional<String> fileRefusal(
      ReadScope read, Map<String, Object> arguments, Path here, boolean glob) {
    String path =
        PATH_KEYS.stream()
            .map(arguments::get)
            .filter(Objects::nonNull)
            .map(Object::toString)
            .findFirst()
            .orElse(".");
    if (!inside(read, here, path)) {
      return Optional.of(
          "jagt refuses reading " + path + ": a read stays inside the round's worktrees.");
    }
    Object pattern = arguments.get("pattern");
    if (glob && pattern != null && !globInside(read, here, pattern.toString())) {
      return Optional.of(
          "jagt refuses the pattern " + pattern + ": a read stays inside the round's worktrees.");
    }
    return Optional.empty();
  }

  private static boolean globInside(ReadScope read, Path here, String pattern) {
    if (GLOB_ESCAPE.matcher(pattern).find() || pattern.startsWith("~")) {
      return false;
    }
    return !pattern.startsWith("/") || inside(read, here, pattern.split("[*?\\[{]", 2)[0]);
  }

  static boolean inside(ReadScope read, Path here, String path) {
    if (path.startsWith("~")) {
      return false;
    }
    Path target = real(here.resolve(path));
    return read.roots().stream().map(ReadPaths::real).anyMatch(target::startsWith);
  }

  static boolean isRoot(ReadScope read, Path here, String path) {
    Path target = real(here.resolve(path));
    return read.roots().stream().map(ReadPaths::real).anyMatch(target::equals);
  }

  /** A link inside a worktree may point anywhere, so a path is judged where it really leads. */
  static Path real(Path path) {
    Path absolute = path.toAbsolutePath().normalize();
    try {
      return absolute.toRealPath();
    } catch (IOException _) {
      Path parent = absolute.getParent();
      return parent == null ? absolute : real(parent).resolve(absolute.getFileName());
    }
  }
}
