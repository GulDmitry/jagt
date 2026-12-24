package dev.jagt.orchestrator.job.checker.wiring;

import static dev.jagt.orchestrator.job.TestAskedDeployBuilder.askedDeploy;
import static dev.jagt.orchestrator.job.checker.wiring.TestCheckerJobsBuilder.checkerJobs;
import static dev.jagt.orchestrator.job.checker.wiring.TestCheckerLedgersBuilder.checkerLedgers;
import static dev.jagt.orchestrator.job.checker.wiring.TestRoleKitsBuilder.roleKits;
import static dev.jagt.orchestrator.service.TestOrchestratorPathsBuilder.orchestratorPaths;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.flow.view.TaskView.RoleResult;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.assistant.TicketTexts;
import dev.jagt.orchestrator.service.role.RoleKits;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.acceptance.AcceptanceEnding;
import dev.jagt.orchestrator.testing.FakeClock;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class CheckerResultsTest {

  private static final String TIPS = "proj@0123456789abcdef";

  private final ConfigService config = mock(ConfigService.class);

  private CheckerLedgers ledgers;
  private CheckerResults results;

  @BeforeEach
  void resultsOverTheAcceptanceKit(@TempDir Path root) throws IOException {
    Files.createDirectories(root.resolve("roles/acceptance"));
    Files.copy(
        Path.of("../../roles/acceptance/role.yml.dist"),
        root.resolve("roles/acceptance/role.yml.dist"));
    OrchestratorPaths paths = orchestratorPaths().withRoot(root).build();
    ledgers = checkerLedgers().build(paths, mock(TicketTexts.class));
    when(config.load()).thenReturn(checkerJobs().enabled("acceptance"));
    results = new CheckerResults(new RoleKits(roleKits().build(paths, config)), ledgers);
  }

  @ParameterizedTest
  @EnumSource(
      value = AcceptanceEnding.class,
      names = {"PASSED", "NOT_MET", "UNPROVABLE", "FAILED"})
  void showsWhatTheCheckFoundOnTheDeployTip(AcceptanceEnding ending) {
    ledgers.records("acceptance").put("ABC-42", "digest", TIPS, ending, "https://dev.example.test");

    List<RoleResult> found = results.of("ABC-42", askedDeploy().build());

    assertThat(found)
        .containsExactly(
            new RoleResult(
                "acceptance", ending, TIPS, "https://dev.example.test", new FakeClock().millis()));
  }

  @ParameterizedTest
  @EnumSource(
      value = AcceptanceEnding.class,
      names = {"WAITING", "DECLINED", "DISPUTED", "ESCALATED", "DROPPED", "GONE"})
  void showsNothingWhereTheCheckEndedNoResult(AcceptanceEnding ending) {
    ledgers.records("acceptance").put("ABC-42", "digest", TIPS, ending, "");

    assertThat(results.of("ABC-42", askedDeploy().build())).isEmpty();
  }

  @Tag("scenario:board-judgement/a-later-deploy-or-a-disabled-role")
  @Test
  void showsNothingWhereTheCheckReadAnOlderTip() {
    ledgers
        .records("acceptance")
        .put("ABC-42", "digest", "proj@fedcba9876543210", AcceptanceEnding.PASSED, "");

    assertThat(results.of("ABC-42", askedDeploy().build())).isEmpty();
  }

  @Test
  void showsNothingWhereNoDeployIsLive() {
    ledgers.records("acceptance").put("ABC-42", "digest", TIPS, AcceptanceEnding.PASSED, "");
    TaskState undeployed = TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build();

    assertThat(results.of("ABC-42", undeployed)).isEmpty();
  }

  @Tag("scenario:board-judgement/a-later-deploy-or-a-disabled-role")
  @Test
  void showsNothingWhereTheRoleIsDisabled() {
    ledgers.records("acceptance").put("ABC-42", "digest", TIPS, AcceptanceEnding.PASSED, "");
    when(config.load()).thenReturn(ConfigFile.defaults());

    assertThat(results.of("ABC-42", askedDeploy().build())).isEmpty();
  }
}
