package dev.jagt.orchestrator.adapter.instance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.host.HostMachine;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class InstanceCommandInterruptTest {

  private final HostMachine host = mock(HostMachine.class);
  private final Clock clock = mock(Clock.class);
  private final ByteArrayOutputStream err = new ByteArrayOutputStream();
  private final InstanceCommand command =
      new InstanceCommand(
          host,
          clock,
          new PrintStream(new ByteArrayOutputStream(), true, StandardCharsets.UTF_8),
          new PrintStream(err, true, StandardCharsets.UTF_8));

  @Test
  void exitsOneSayingInterruptedAndKeepsTheInterruptWhereTheStartIsInterrupted(@TempDir Path parent)
      throws Exception {
    when(host.jar()).thenReturn(Optional.of(FakeBoard.jar(parent.resolve("fake.jar"))));
    when(clock.instant())
        .thenAnswer(_ -> {
          Thread.currentThread().interrupt();
          return Instant.parse("2026-01-01T00:00:00Z");
        });
    Path copies = Files.createDirectories(parent.resolve("copies"));

    try {
      int exit = command.run(List.of("start", "t1", "--in", copies.toString()));
      boolean interrupted = Thread.interrupted();

      assertThat(exit).isEqualTo(1);
      assertThat(err.toString(StandardCharsets.UTF_8)).contains("interrupted");
      assertThat(interrupted).isTrue();
    } finally {
      Thread.interrupted();
      command.run(List.of("stop", "t1", "--in", copies.toString()));
    }
  }
}
