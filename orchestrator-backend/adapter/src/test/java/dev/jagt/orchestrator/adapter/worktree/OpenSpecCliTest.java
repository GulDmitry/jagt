package dev.jagt.orchestrator.adapter.worktree;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.port.host.Processes;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class OpenSpecCliTest {

  private static final List<String> VERSION = List.of("/bin/openspec", "--version");

  private final HostMachine host = mock(HostMachine.class);
  private final Processes processes = mock(Processes.class);

  @ParameterizedTest
  @ValueSource(strings = {"2.4.1", "1.16.1", "2.3.9", "2.4"})
  void refusesCliOlderThanTheMinimumNamingTheInstall(String version, @TempDir Path directory) {
    when(host.resolve("openspec")).thenReturn("/bin/openspec");
    when(processes.run(eq(directory), any(Duration.class), anyMap(), eq(VERSION)))
        .thenReturn(new Processes.Result(0, version + "\n", ""));
    OpenSpecCli cli = new OpenSpecCli(processes, host);

    assertThatThrownBy(() -> cli.requireSupported(directory))
        .isInstanceOf(PortFailure.class)
        .hasMessageContaining(version)
        .hasMessageContaining("npm i -g @fission-ai/openspec@2.4.2");
  }

  @ParameterizedTest
  @ValueSource(strings = {"2.4.2", "2.10.0", "3.0.0", "v2.5.1", "2.5", "2.4.2.0.1"})
  void acceptsCliAtOrAboveTheMinimumComparingByNumber(String version) {
    when(host.resolve("openspec")).thenReturn("/bin/openspec");
    when(processes.run(any(), any(), any(), eq(VERSION)))
        .thenReturn(new Processes.Result(0, version + "\n", ""));

    assertThatCode(() -> new OpenSpecCli(processes, host).requireSupported(Path.of(".")))
        .doesNotThrowAnyException();
  }

  @Test
  void refusesCliAnsweringNoVersion(@TempDir Path directory) {
    when(host.resolve("openspec")).thenReturn("/bin/openspec");
    when(processes.run(eq(directory), any(Duration.class), anyMap(), eq(VERSION)))
        .thenReturn(new Processes.Result(1, "", "boom"));
    OpenSpecCli cli = new OpenSpecCli(processes, host);

    assertThatThrownBy(() -> cli.requireSupported(directory))
        .isInstanceOf(PortFailure.class)
        .hasMessageContaining("boom")
        .hasMessageContaining("needs 2.4.2 or newer");
  }

  @Test
  void refusesWhereNoCliIsInstalledNamingTheInstall(@TempDir Path directory) {
    when(host.resolve("openspec")).thenReturn("openspec");
    OpenSpecCli cli = new OpenSpecCli(processes, host);

    assertThatThrownBy(() -> cli.requireSupported(directory))
        .isInstanceOf(PortFailure.class)
        .hasMessageContaining("npm i -g @fission-ai/openspec@2.4.2");
  }

  @Nested
  class ArchiveReports {
    @Test
    void refusesWithTheCodeTheMessageAndTheFixOfEveryDiagnostic() {
      OpenSpecCli.ArchiveReport report =
          OpenSpecCli.ArchiveReport.of(
              new Processes.Result(
                  1,
                  """
                  {"archive":null,"status":[
                  {"severity":"error","code":"archive_change_not_found","message":"no such change"},
                  {"severity":"error","code":"archive_spec_validation_failed","message":"failed","fix":"add retire_capabilities"}]}
                  """,
                  ""));

      assertThat(report.refusal())
          .contains(
              "archive_change_not_found: no such change\n"
                  + "archive_spec_validation_failed: failed\nfix: add retire_capabilities");
    }

    @Test
    void refusesWithTheRawOutputWhereTheCliAnswersNoJson() {
      OpenSpecCli.ArchiveReport report =
          OpenSpecCli.ArchiveReport.of(new Processes.Result(1, "", "unknown option"));

      assertThat(report.refusal()).contains("unknown option");
    }

    @Test
    void keepsTheWarningsOfAnArchiveThatSucceeded() {
      OpenSpecCli.ArchiveReport report =
          OpenSpecCli.ArchiveReport.of(
              new Processes.Result(
                  0,
                  """
                  {"archive":{"change":"abc-42","warnings":["board - capability retired"]}}
                  """,
                  ""));

      assertThat(report.refusal()).isEmpty();
      assertThat(report.warnings()).containsExactly("board - capability retired");
    }
  }
}
