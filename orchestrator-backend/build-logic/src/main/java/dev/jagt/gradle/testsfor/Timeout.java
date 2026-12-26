package dev.jagt.gradle.testsfor;

import dev.jagt.gradle.exec.BinaryOnPath;
import java.util.List;

/** The binary bounding a printed line: GNU {@code timeout}, else coreutils {@code gtimeout}. */
public record Timeout(String binary) {

  private static final List<String> CANDIDATES = List.of("timeout", "gtimeout");

  public static Timeout on(String path) {
    return new Timeout(
        CANDIDATES.stream()
            .filter(name -> BinaryOnPath.onPath(name, path).isPresent())
            .findFirst()
            .orElse(""));
  }

  public boolean missing() {
    return binary.isEmpty();
  }

  public String limit(int seconds) {
    return missing() ? "" : binary + " " + seconds + " ";
  }
}
