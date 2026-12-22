package dev.jagt.orchestrator.adapter.worktree;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class OpenSpecFoldWarningsTest {

  private final HostMachine host = mock(HostMachine.class);
  private final Processes processes = mock(Processes.class);

  @Test
  void logsEveryWarningOfTheArchiveThatFoldedTheChange(@TempDir Path worktree) throws IOException {
    when(host.resolve("openspec")).thenReturn("/bin/openspec");
    TestOpenSpecChangeBuilder.change(worktree.resolve("openspec/changes/abc-42")).build();
    when(processes.run(
            any(Path.class),
            any(Duration.class),
            anyMap(),
            argThat((List<String> command) -> command.contains("--version"))))
        .thenReturn(new Processes.Result(0, "2.4.2\n", ""));
    when(processes.run(
            any(Path.class),
            any(Duration.class),
            anyMap(),
            argThat((List<String> command) -> command.contains("validate"))))
        .thenReturn(new Processes.Result(0, "{\"items\":[{\"valid\":true,\"issues\":[]}]}", ""));
    when(processes.run(
            any(Path.class),
            any(Duration.class),
            anyMap(),
            argThat((List<String> command) -> command.contains("archive"))))
        .thenReturn(
            new Processes.Result(
                0,
                """
                {"archive":{"change":"abc-42","warnings":["board retired","git retired"]}}
                """,
                ""));

    try (FakeLogCapture log = new FakeLogCapture(OpenSpec.class)) {
      new OpenSpec(new OpenSpecCli(processes, host)).fold(worktree, null, "ABC-42");

      assertThat(log.events())
          .filteredOn(event -> "archive warned".equals(event.getMessage()))
          .flatExtracting(event ->
              event.getKeyValuePairs().stream().map(pair -> pair.key + "=" + pair.value).toList())
          .contains("ref=abc-42", "said=board retired", "said=git retired");
    }
  }
}
