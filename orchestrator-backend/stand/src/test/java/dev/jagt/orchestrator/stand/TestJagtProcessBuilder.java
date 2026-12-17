package dev.jagt.orchestrator.stand;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.file.Path;
import java.time.Duration;
import lombok.With;

@With
public record TestJagtProcessBuilder(Path root, Duration startup) {

  public static TestJagtProcessBuilder jagtProcess(Path root) {
    return new TestJagtProcessBuilder(root, Duration.ofMinutes(5));
  }

  public JagtProcess build(StandBoard board, JagtProcess.Launcher launcher) {
    return new JagtProcess(
        root,
        8123,
        board,
        launcher,
        startup,
        new StandConsole(new PrintStream(OutputStream.nullOutputStream(), false, UTF_8)));
  }
}
