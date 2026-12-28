package dev.jagt.orchestrator;

import java.nio.file.Path;
import java.util.Set;
import java.util.stream.Collectors;

final class CommitExceptions {

  private CommitExceptions() {}

  static Set<String> shas(Path file) {
    return SourceRoots.read(file)
        .lines()
        .filter(line -> !line.isBlank())
        .map(line -> line.split(" ", 2)[0])
        .collect(Collectors.toSet());
  }
}
