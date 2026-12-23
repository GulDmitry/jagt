package dev.jagt.orchestrator.adapter.flows;

import static dev.jagt.orchestrator.adapter.flows.TestAcceptanceRoleSettingsBuilder.acceptanceRoleSettings;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.adapter.FakeProcesses;
import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.port.host.Layout;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.host.layout.MarkerPaths;
import dev.jagt.orchestrator.port.worktree.FlowRunner.FlowResult;
import dev.jagt.orchestrator.port.worktree.FlowRunner.Verdict;
import dev.jagt.orchestrator.service.master.ActStops;
import dev.jagt.orchestrator.service.role.RoleKits;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FlowsRunnerTest {

  @Test
  void everyFlowIsUnprovableAndNothingRunsWhereTheFolderNamesNoDriver(@TempDir Path root)
      throws Exception {
    Processes processes = mock(Processes.class);

    List<FlowResult> results =
        new FlowsRunner(
                acceptanceRoleSettings()
                    .withRoot(root)
                    .build(mock(AgentTranscript.class), mock(ActStops.class)),
                new PlaywrightRunner(processes),
                new FlowsSetup(processes, new MarkerPaths(new Layout(root, null))))
            .run("acceptance", root, List.of("AC-1", "AC-2"), "https://alpha.test");

    assertThat(results)
        .extracting(FlowResult::verdict)
        .containsExactly(Verdict.UNPROVABLE, Verdict.UNPROVABLE);
    verify(processes, never()).run(any(), any(), anyMap(), anyList());
  }

  @Test
  void everyFlowIsUnprovableAndTheFlowsCommandDoesNotRunWhenTheSetupFails(
      @TempDir Path root, @TempDir Path flowsDir) throws Exception {
    FakeProcesses processes = new FakeProcesses();
    RoleKits kits =
        acceptanceRoleSettings()
            .withRoot(root)
            .build(mock(AgentTranscript.class), mock(ActStops.class));
    Files.writeString(
        root.resolve("roles/acceptance/role.yml"),
        "flows: {driver: playwright, path: "
            + flowsDir
            + ", command: [npx, test], setup: [npm, ci]}\n");

    List<FlowResult> results =
        new FlowsRunner(
                kits,
                new PlaywrightRunner(processes),
                new FlowsSetup(processes, new MarkerPaths(new Layout(root, null))))
            .run("acceptance", root, List.of("AC-1"), "https://alpha.test");

    assertThat(results)
        .singleElement()
        .satisfies(result -> {
          assertThat(result.verdict()).isEqualTo(Verdict.UNPROVABLE);
          assertThat(result.reason()).contains("setup failed");
        });
    assertThat(processes.command()).contains("ci");
  }

  @Test
  void theFlowsCommandRunsAfterTheSetupSucceeds(@TempDir Path root, @TempDir Path flowsDir)
      throws Exception {
    FakeProcesses processes =
        new FakeProcesses()
            .answering(new Processes.Result(0, "", ""), "ci")
            .answering(new Processes.Result(0, "{\"suites\":[]}", ""), "--reporter=json");
    RoleKits kits =
        acceptanceRoleSettings()
            .withRoot(root)
            .build(mock(AgentTranscript.class), mock(ActStops.class));
    Files.writeString(
        root.resolve("roles/acceptance/role.yml"),
        "flows: {driver: playwright, path: "
            + flowsDir
            + ", command: [npx, test], setup: [npm, ci]}\n");

    new FlowsRunner(
            kits,
            new PlaywrightRunner(processes),
            new FlowsSetup(processes, new MarkerPaths(new Layout(root, null))))
        .run("acceptance", root, List.of("AC-1"), "https://alpha.test");

    assertThat(processes.issued()).hasSize(2);
    assertThat(processes.issued().getFirst()).contains("ci");
    assertThat(processes.issued().getLast()).contains("--reporter=json");
  }

  @Test
  void everyFlowIsUnprovableForRoleThatIsNotInstalled(@TempDir Path root) throws Exception {
    Processes processes = mock(Processes.class);

    List<FlowResult> results =
        new FlowsRunner(
                acceptanceRoleSettings()
                    .withRoot(root)
                    .build(mock(AgentTranscript.class), mock(ActStops.class)),
                new PlaywrightRunner(processes),
                new FlowsSetup(processes, new MarkerPaths(new Layout(root, null))))
            .run("audit", root, List.of("AC-1"), "https://alpha.test");

    assertThat(results)
        .singleElement()
        .satisfies(result -> {
          assertThat(result.verdict()).isEqualTo(Verdict.UNPROVABLE);
          assertThat(result.reason()).contains("no role audit is installed");
        });
  }
}
