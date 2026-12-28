package dev.jagt.orchestrator;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

final class TrackedSources {

  private TrackedSources() {}

  static List<Path> ending(String... suffixes) {
    return DocFiles.trackedFiles().stream()
        .filter(file -> !file.startsWith("openspec/changes/archive/"))
        .filter(file -> Stream.of(suffixes).anyMatch(file::endsWith))
        .map(file -> Path.of("..", file))
        .filter(Files::isRegularFile)
        .toList();
  }
}
