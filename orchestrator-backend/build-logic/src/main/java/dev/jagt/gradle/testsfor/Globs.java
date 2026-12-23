package dev.jagt.gradle.testsfor;

import java.nio.file.FileSystems;
import java.nio.file.Path;
import java.util.List;

final class Globs {

  private Globs() {}

  static boolean matchesAny(String glob, List<String> paths) {
    var matcher = FileSystems.getDefault().getPathMatcher("glob:" + glob);
    return paths.stream()
        .anyMatch(path -> matcher.matches(Path.of(path)) || matcher.matches(Path.of("/" + path)));
  }
}
