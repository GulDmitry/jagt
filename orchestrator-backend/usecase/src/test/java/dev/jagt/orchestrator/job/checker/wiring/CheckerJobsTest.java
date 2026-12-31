package dev.jagt.orchestrator.job.checker.wiring;

import static dev.jagt.orchestrator.job.checker.wiring.TestCheckerJobsBuilder.checkerJobs;
import static dev.jagt.orchestrator.job.checker.wiring.TestCheckerLedgersBuilder.checkerLedgers;
import static dev.jagt.orchestrator.job.checker.wiring.TestRoleKitsBuilder.roleKits;
import static dev.jagt.orchestrator.service.TestOrchestratorPathsBuilder.orchestratorPaths;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.job.TaskJob;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.assistant.TicketTexts;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class CheckerJobsTest {

  private final ConfigService config = mock(ConfigService.class);
  private final CheckerReaders readers = mock(CheckerReaders.class, RETURNS_DEEP_STUBS);
  private final CheckerActs acts = mock(CheckerActs.class, RETURNS_DEEP_STUBS);
  private final TicketTexts tickets = mock(TicketTexts.class);
  private final CheckerOutsideReads outside = mock(CheckerOutsideReads.class);

  @ParameterizedTest
  @ValueSource(
      strings = {"[audit, audit-again, audit-decline]", "[audit, audit-decline]", "[audit]"})
  void everyInstalledCheckerRunsItsOwnJobsBesideAcceptance(String readSteps, @TempDir Path root)
      throws Exception {
    Files.createDirectories(root.resolve("roles/acceptance"));
    Files.copy(
        Path.of("../../roles/acceptance/role.yml.dist"),
        root.resolve("roles/acceptance/role.yml.dist"));
    Files.createDirectories(root.resolve("roles/audit"));
    Files.writeString(
        root.resolve("roles/audit/role.yml"),
        Files.readString(Path.of("src/test/resources/checker-fixture/roles/audit/role.yml"))
            .replace("[audit, audit-again, audit-decline]", readSteps));
    OrchestratorPaths paths = orchestratorPaths().withRoot(root).build();
    var kits = roleKits().build(paths, config);

    List<TaskJob> jobs =
        checkerJobs()
            .build(kits, readers, acts, checkerLedgers().build(paths, tickets), outside)
            .jobs();

    assertThat(jobs)
        .extracting(TaskJob::id)
        .containsExactlyInAnyOrder(
            "acceptance-check",
            "acceptance-wait",
            "acceptance-decline",
            "audit-check",
            "audit-wait",
            "audit-decline");
  }
}
