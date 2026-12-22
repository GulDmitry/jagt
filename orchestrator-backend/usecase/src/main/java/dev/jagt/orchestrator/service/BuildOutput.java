package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.port.host.Processes;
import java.util.List;

/** What a failed command's output relays: the tail of its error stream, else of its output. */
final class BuildOutput {

  /** A whole build log is not a brief. */
  private static final int LINES = 40;

  private BuildOutput() {}

  static String tail(Processes.Result result) {
    String[] lines =
        (result.stderr().isBlank() ? result.stdout() : result.stderr()).strip().split("\n");
    return String.join(
        "\n", List.of(lines).subList(Math.max(0, lines.length - LINES), lines.length));
  }
}
