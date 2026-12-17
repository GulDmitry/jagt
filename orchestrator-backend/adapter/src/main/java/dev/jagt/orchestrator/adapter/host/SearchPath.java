package dev.jagt.orchestrator.adapter.host;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Predicate;
import org.jspecify.annotations.Nullable;

/** Directories searched for an executable name, and the test for one. */
final class SearchPath {

  private static final List<List<String>> HOME_BIN_DIRS =
      List.of(
          List.of(".local", "bin"),
          List.of("Library", "Application Support", "JetBrains", "Toolbox", "scripts"),
          List.of(".local", "share", "JetBrains", "Toolbox", "scripts"));

  private SearchPath() {}

  static @Nullable String firstMatch(List<String> dirs, String name, Predicate<Path> isExecutable) {
    for (String dir : dirs) {
      if (dir.isBlank()) {
        continue;
      }
      Path candidate = Path.of(dir, name);
      if (isExecutable.test(candidate)) {
        return candidate.toString();
      }
    }
    return null;
  }

  static List<String> split(@Nullable String pathEnv) {
    return pathEnv == null || pathEnv.isBlank() ? List.of() : List.of(pathEnv.split(":"));
  }

  static List<String> homeBinDirs(@Nullable String userHome) {
    if (userHome == null || userHome.isBlank()) {
      return List.of();
    }
    return HOME_BIN_DIRS.stream()
        .map(segments -> segments.stream().reduce(Path.of(userHome), Path::resolve, (_, b) -> b))
        .map(Path::toString)
        .toList();
  }

  static boolean isExecutableFile(Path path) {
    return Files.isRegularFile(path) && Files.isExecutable(path);
  }
}
