package dev.jagt.orchestrator.job.checker.wiring;

import static dev.jagt.orchestrator.job.TestAcceptanceVerdictBuilder.acceptanceVerdict;
import static dev.jagt.orchestrator.job.TestAskedDeployBuilder.askedDeploy;
import static dev.jagt.orchestrator.job.checker.TestAnswerBuilder.answer;
import static dev.jagt.orchestrator.job.checker.wiring.TestCheckerJobsBuilder.checkerJobs;
import static dev.jagt.orchestrator.job.checker.wiring.TestCheckerLedgersBuilder.checkerLedgers;
import static dev.jagt.orchestrator.job.checker.wiring.TestRoleKitsBuilder.roleKits;
import static dev.jagt.orchestrator.service.TestOrchestratorPathsBuilder.orchestratorPaths;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.job.TaskJob;
import dev.jagt.orchestrator.job.checker.CheckerOutcomes;
import dev.jagt.orchestrator.job.checker.CheckerReads;
import dev.jagt.orchestrator.job.checker.CheckerReads.CheckedVerdict;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.assistant.TicketTexts;
import dev.jagt.orchestrator.task.acceptance.AcceptanceEnding;
import dev.jagt.orchestrator.testing.FakeCodeHost;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CheckerJobsRunTest {

  private final ConfigService config = mock(ConfigService.class);
  private final CheckerReaders readers = mock(CheckerReaders.class, RETURNS_DEEP_STUBS);
  private final CheckerActs acts = mock(CheckerActs.class, RETURNS_DEEP_STUBS);
  private final TicketTexts tickets = mock(TicketTexts.class);

  @Test
  void theSecondCheckersCheckReadsItsOwnStepAndEndsInItsOwnOutcomesAtDeploy(@TempDir Path root)
      throws Exception {
    Files.createDirectories(root.resolve("roles/audit"));
    Files.copy(
        Path.of("src/test/resources/checker-fixture/roles/audit/role.yml"),
        root.resolve("roles/audit/role.yml"));
    OrchestratorPaths paths = orchestratorPaths().withRoot(root).build();
    when(config.load()).thenReturn(checkerJobs().enabled("audit"));
    var kits = roleKits().build(paths, config);
    var auditKit = kits.getFirst();
    CheckerReads reads = readers.reads(auditKit);
    CheckerOutcomes outcomes = acts.outcomes(auditKit);
    when(reads.check(any(), any(), any(), any(), eq(0)))
        .thenReturn(new CheckedVerdict(answer().of(acceptanceVerdict().build()), ""));
    when(outcomes.apply(any(), any(), any())).thenReturn(AcceptanceEnding.PASSED);
    var outside = new CheckerOutsideReads(_ -> true, new FakeCodeHost());
    TaskJob audit =
        checkerJobs()
            .build(kits, readers, acts, checkerLedgers().build(paths, tickets), outside)
            .jobs()
            .stream()
            .filter(job -> "audit-check".equals(job.id()))
            .findFirst()
            .orElseThrow();

    audit.run("ABC-42", askedDeploy().build());

    verify(reads).check(eq("ABC-42"), eq("audit"), eq("digest"), any(), eq(0));
    verify(outcomes).apply(eq("ABC-42"), any(), any());
  }
}
