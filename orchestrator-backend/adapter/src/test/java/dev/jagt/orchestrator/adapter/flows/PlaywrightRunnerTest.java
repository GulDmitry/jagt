package dev.jagt.orchestrator.adapter.flows;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.role.RoleOptions.Flows;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.worktree.FlowRunner.FlowResult;
import dev.jagt.orchestrator.port.worktree.FlowRunner.Verdict;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;

class PlaywrightRunnerTest {

  private static final String STAGE = "https://alpha.test";

  @Test
  void flowsAreUnprovableWhenNoCommandIsConfigured(@TempDir Path worktree) {
    Processes processes = mock(Processes.class);
    Flows none = new Flows("playwright", "/flows", List.of(), Duration.ofMinutes(1));

    List<FlowResult> results =
        new PlaywrightRunner(processes).run(none, worktree, List.of("AC-1"), STAGE);

    assertThat(results.get(0).verdict()).isEqualTo(Verdict.UNPROVABLE);
    verify(processes, never()).run(any(), any(), anyMap(), anyList());
  }

  @Test
  void flowsAreUnprovableNotFailedWhenTheCommandCannotStart(@TempDir Path worktree) {
    Processes processes = mock(Processes.class);
    Flows flows = new Flows("playwright", "/flows", List.of("no-such-tool"), Duration.ofMinutes(2));
    when(processes.run(any(), any(), anyMap(), anyList()))
        .thenThrow(
            new IllegalStateException("Failed to start command", new IOException("missing")));

    List<FlowResult> results =
        new PlaywrightRunner(processes).run(flows, worktree, List.of("AC-1", "AC-2"), STAGE);

    assertThat(results)
        .extracting(FlowResult::verdict)
        .containsExactly(Verdict.UNPROVABLE, Verdict.UNPROVABLE);
  }

  @Test
  void flowsAreUnprovableWhenTheCommandPrintsNoJsonReport(@TempDir Path worktree) {
    Processes processes = mock(Processes.class);
    Flows flows = new Flows("playwright", "/flows", List.of("npx"), Duration.ofMinutes(2));
    when(processes.run(any(), any(), anyMap(), anyList()))
        .thenReturn(new Processes.Result(1, "", "browser missing"));

    List<FlowResult> results =
        new PlaywrightRunner(processes).run(flows, worktree, List.of("AC-1"), STAGE);

    assertThat(results.get(0).verdict()).isEqualTo(Verdict.UNPROVABLE);
    assertThat(results.get(0).reason()).isEqualTo("no JSON report (exit 1)");
  }

  @Test
  void runsTheConfiguredCommandInTheFlowsRepositoryAndKeepsTheReportInTheWorktree(
      @TempDir Path worktree) throws IOException {
    String json =
        "{\"suites\":[{\"specs\":[{\"title\":\"alpha\",\"tags\":[\"AC-1\"],"
            + "\"tests\":[{\"status\":\"expected\",\"results\":[]}]}]}]}";
    Processes processes = mock(Processes.class);
    Flows flows = new Flows("playwright", "/flows", List.of("npx"), Duration.ofMinutes(2));
    when(processes.run(any(), any(), anyMap(), anyList()))
        .thenReturn(new Processes.Result(0, json, ""));

    List<FlowResult> results =
        new PlaywrightRunner(processes).run(flows, worktree, List.of("AC-1"), STAGE);

    ArgumentCaptor<List<String>> argv = ArgumentCaptor.captor();
    verify(processes)
        .run(
            eq(Path.of("/flows")),
            eq(Duration.ofMinutes(2)),
            eq(Map.of("BASE_URL", STAGE)),
            argv.capture());
    assertThat(argv.getValue())
        .containsSequence(
            "--reporter=json",
            "--output=" + worktree.resolve("acceptance/artifacts"),
            "--grep",
            "AC-1(?![A-Za-z0-9-])");
    assertThat(results.get(0).verdict()).isEqualTo(Verdict.PASSED);
    assertThat(Files.readString(worktree.resolve("acceptance/report.json"))).isEqualTo(json);
  }

  @ParameterizedTest
  @CsvSource({
    "ABC-31, @ABC-31 login, true",
    "ABC-31, @ABC-312, false",
    "ABC-31, @ABC-31-b, false",
    "ABC-31, @ZZ-1, true",
    "a.b, a.b, true",
    "a.b, aXb, false",
    "c(d), c(d), true",
    "c(d), cd, false"
  })
  void flowIdsSelectExactlyTheirOwnTags(
      String asked, String tag, boolean selected, @TempDir Path worktree) {
    Processes processes = mock(Processes.class);
    Flows flows = new Flows("playwright", "/flows", List.of("npx"), Duration.ofMinutes(2));
    when(processes.run(any(), any(), anyMap(), anyList()))
        .thenReturn(new Processes.Result(0, "{\"suites\":[]}", ""));

    new PlaywrightRunner(processes).run(flows, worktree, List.of(asked, "@ZZ-1"), STAGE);

    ArgumentCaptor<List<String>> argv = ArgumentCaptor.captor();
    verify(processes).run(any(), any(), anyMap(), argv.capture());
    assertThat(Pattern.compile(argv.getValue().getLast()).matcher(tag).find()).isEqualTo(selected);
  }

  @Test
  void noFlowsRunNothing(@TempDir Path worktree) {
    Processes processes = mock(Processes.class);
    Flows flows = new Flows("playwright", "/flows", List.of("npx"), Duration.ofMinutes(2));

    List<FlowResult> results =
        new PlaywrightRunner(processes).run(flows, worktree, List.of(), STAGE);

    assertThat(results).isEmpty();
  }
}
