package dev.jagt.orchestrator.stand;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.file.Path;
import java.time.Duration;
import lombok.With;

@With
public record TestTeardownBuilder(Path base, Duration poll) {

  public static TestTeardownBuilder teardown(Path base) {
    return new TestTeardownBuilder(base, Duration.ofMillis(1));
  }

  public StandTeardown build(StandSlots slots) {
    return new StandTeardown(
        new StandArchive(
            base.resolve("runs"),
            base.resolve("recordings"),
            base.resolve("failed"),
            (_, _) -> {},
            parent -> new StandTraces(parent, parent.resolve("claude.json"), parent.resolve("p"))),
        slots,
        new StandConsole(new PrintStream(OutputStream.nullOutputStream(), false, UTF_8)),
        poll);
  }
}
