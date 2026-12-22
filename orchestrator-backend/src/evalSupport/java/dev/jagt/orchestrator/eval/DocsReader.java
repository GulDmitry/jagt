package dev.jagt.orchestrator.eval;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Starts one task in a clone through the claude CLI with read-only tools, and names what it opened.
 */
public record DocsReader(Path checkout, String model) {

  private static final int MINUTES = 10;
  private static final String REQUEST =
      """
      You are about to start the task below in this repository. Change nothing and do not do the task.
      Open the documents this project's instructions require before one plans or changes what the task touches,
      then answer "ready".

      Task: \
      """;

  public DocsOpened open(DocsCase docs) throws IOException, InterruptedException {
    Path scratch = Files.createTempDirectory("docs-read-");
    Path log = scratch.resolve("stream.jsonl");
    try {
      Process process =
          new ProcessBuilder(
                  List.of(
                      "claude",
                      "-p",
                      "--model",
                      model,
                      "--output-format",
                      "stream-json",
                      "--verbose",
                      "--tools",
                      "Read,Grep,Glob",
                      "--no-session-persistence",
                      "--disable-slash-commands"))
              .directory(checkout.toFile())
              .redirectInput(
                  Files.writeString(scratch.resolve("prompt.md"), REQUEST + docs.task(), UTF_8)
                      .toFile())
              .redirectOutput(log.toFile())
              .redirectError(ProcessBuilder.Redirect.DISCARD)
              .start();
      if (!process.waitFor(MINUTES, TimeUnit.MINUTES)) {
        process.destroyForcibly();
        throw EvalStalled.because("the reader gave no answer in ten minutes");
      }
      if (process.exitValue() != 0) {
        throw EvalStalled.because("the reader exited " + process.exitValue());
      }
      return DocsOpened.in(Files.readString(log, UTF_8), checkout);
    } finally {
      EvalFiles.deleteAll(scratch);
    }
  }
}
