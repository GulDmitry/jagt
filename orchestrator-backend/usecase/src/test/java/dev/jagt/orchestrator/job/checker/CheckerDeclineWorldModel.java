package dev.jagt.orchestrator.job.checker;

import static dev.jagt.orchestrator.job.TestAcceptanceEnvironmentBuilder.acceptanceEnvironment;
import static dev.jagt.orchestrator.job.checker.TestCheckerCheckJobBuilder.checkerCheckJob;
import static dev.jagt.orchestrator.service.TestOrchestratorPathsBuilder.orchestratorPaths;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.assistant.TicketTexts;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;

record CheckerDeclineWorldModel(
    ConfigService config,
    CheckerReads reader,
    CheckerOutcomes outcomes,
    CheckerRecords records,
    CheckerDeclineJob job) {

  static CheckerDeclineWorldModel anAcceptanceRoleWatchingOneEnvironment(Path root) {
    ConfigService config = mock(ConfigService.class);
    CheckerReads reader = mock(CheckerReads.class);
    CheckerOutcomes outcomes = mock(CheckerOutcomes.class);
    when(config.load()).thenReturn(checkerCheckJob().config());
    OrchestratorPaths paths = orchestratorPaths().withRoot(root).build();
    acceptanceEnvironment().build(root);
    CheckerRecords records =
        new CheckerRecords(
            paths.markerPaths(), paths.olderPlacements(), new FakeClock(), "acceptance");
    CheckerDeclineJob job =
        checkerCheckJob()
            .buildDecline(
                config, paths, reader, records, outcomes, mock(TicketTexts.class), new FakeClock());
    return new CheckerDeclineWorldModel(config, reader, outcomes, records, job);
  }
}
