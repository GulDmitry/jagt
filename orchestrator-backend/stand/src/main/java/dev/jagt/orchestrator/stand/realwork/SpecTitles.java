package dev.jagt.orchestrator.stand.realwork;

import dev.jagt.orchestrator.stand.StandFailure;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

final class SpecTitles {

  private static final String HEADING = "### Requirement: ";

  private final Path specs;

  SpecTitles(Path specs) {
    this.specs = specs;
  }

  boolean holds(Owed owed) {
    Path spec = specs.resolve(owed.capability()).resolve("spec.md");
    if (!Files.isRegularFile(spec)) {
      return false;
    }
    try (Stream<String> lines = Files.lines(spec)) {
      return lines.anyMatch((HEADING + owed.requirement())::equals);
    } catch (IOException e) {
      throw new StandFailure("cannot read " + spec, e);
    }
  }
}
