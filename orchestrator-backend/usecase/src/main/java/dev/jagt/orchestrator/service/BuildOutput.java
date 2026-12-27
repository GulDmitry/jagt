package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.task.text.ListTail;
import java.util.List;

/** What a failed command's output relays: the tail of its error stream, else of its output. */
public final class BuildOutput {

  /** A whole build log is not a brief. */
  private static final int LINES = 40;

  private BuildOutput() {}

  public static String tail(Processes.Result result) {
    String[] lines =
        (result.stderr().isBlank() ? result.stdout() : result.stderr()).strip().split("\n");
    return String.join("\n", ListTail.last(List.of(lines), LINES));
  }
}
