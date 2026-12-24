package dev.jagt.orchestrator.job.checker;

import static dev.jagt.orchestrator.job.TestAcceptanceEnvironmentBuilder.acceptanceEnvironment;
import static dev.jagt.orchestrator.job.checker.TestAnswerBuilder.answer;
import static dev.jagt.orchestrator.job.checker.TestCheckerCheckJobBuilder.checkerCheckJob;
import static dev.jagt.orchestrator.job.checker.TestDeclinedDeployBuilder.declinedDeploy;
import static dev.jagt.orchestrator.job.checker.TestTaskReducerBuilder.taskReducer;
import static dev.jagt.orchestrator.service.TestOrchestratorPathsBuilder.orchestratorPaths;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.assistant.TicketTexts;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.acceptance.AcceptanceDecline;
import dev.jagt.orchestrator.task.acceptance.AcceptanceEnding;
import dev.jagt.orchestrator.task.acceptance.AcceptanceVerdict;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CheckerDeclineJobTest {

  @TempDir private Path root;
  private final ConfigService config = mock(ConfigService.class);
  private final CheckerReads reader = mock(CheckerReads.class);
  private final CheckerOutcomes outcomes = mock(CheckerOutcomes.class);
  private CheckerRecords records;
  private CheckerDeclineJob job;

  @BeforeEach
  void anAcceptanceRoleWatchingOneEnvironment() {
    when(config.load()).thenReturn(checkerCheckJob().config());
    OrchestratorPaths paths = orchestratorPaths().withRoot(root).build();
    acceptanceEnvironment().build(root);
    records =
        new CheckerRecords(
            paths.markerPaths(), paths.olderPlacements(), new FakeClock(), "acceptance");
    job =
        checkerCheckJob()
            .buildDecline(
                config, paths, reader, records, outcomes, mock(TicketTexts.class), new FakeClock());
  }

  @Test
  void readsTheSessionsReasonBackToAcceptanceOnceItRepliedToTheRound() {
    AcceptanceDecline accepted = new AcceptanceDecline("proj@0123456789abcdef", "", "");
    when(reader.decline(any(), any(), any(), any())).thenReturn(answer().of(accepted));
    records.put("ABC-42", "digest", "proj@0123456789abcdef", AcceptanceEnding.NOT_MET, "");

    job.run(
        "ABC-42",
        declinedDeploy()
            .build()
            .withWork(w ->
                w.withSession(
                    Session.startedOver(Session.defaults())
                        .withReportedAt(new FakeClock().millis() + 1000))));

    verify(outcomes).declined(eq("ABC-42"), eq(accepted), eq(false));
  }

  @Test
  void readsNothingBeforeTheSessionRepliedToTheRound() {
    records.put("ABC-42", "digest", "proj@0123456789abcdef", AcceptanceEnding.NOT_MET, "");

    job.run(
        "ABC-42",
        declinedDeploy()
            .build()
            .withWork(
                w -> w.withSession(Session.startedOver(Session.defaults()).withReportedAt(1))));

    verify(reader, never()).decline(any(), any(), any(), any());
  }

  @Test
  void readsNothingOnceTheDisputeWentToTheHuman() {
    records.put("ABC-42", "digest", "proj@0123456789abcdef", AcceptanceEnding.ESCALATED, "");

    job.run(
        "ABC-42",
        declinedDeploy()
            .build()
            .withWork(w ->
                w.withSession(
                    Session.startedOver(Session.defaults())
                        .withReportedAt(new FakeClock().millis() + 1000))));

    verify(reader, never()).decline(any(), any(), any(), any());
  }

  @Test
  void marksTheSecondReadAsAnotherDisputeWhereOneStandsAlready() {
    AcceptanceDecline disputed =
        new AcceptanceDecline("proj@0123456789abcdef", "", "still unsorted");
    when(reader.decline(any(), any(), any(), any())).thenReturn(answer().of(disputed));
    records.put("ABC-42", "digest", "proj@0123456789abcdef", AcceptanceEnding.DISPUTED, "");

    job.run(
        "ABC-42",
        declinedDeploy()
            .build()
            .withWork(w ->
                w.withSession(
                    Session.startedOver(Session.defaults())
                        .withReportedAt(new FakeClock().millis() + 1000))));

    verify(outcomes).declined(eq("ABC-42"), eq(disputed), eq(true));
  }

  @Test
  void readsTheDeclineAgainAfterRestartDuringItsRead() {
    AcceptanceDecline accepted = new AcceptanceDecline("proj@0123456789abcdef", "", "");
    when(reader.decline(any(), any(), any(), any())).thenReturn(answer().of(accepted));
    records.put("ABC-42", "digest", "proj@0123456789abcdef", AcceptanceEnding.NOT_MET, "");
    TaskState reading =
        taskReducer()
            .build()
            .turns()
            .relayed(
                declinedDeploy()
                    .build()
                    .withWork(w ->
                        w.withSession(
                            Session.startedOver(Session.defaults())
                                .withReportedAt(new FakeClock().millis() + 1000))),
                "decline",
                "digest",
                "",
                1);

    job.run("ABC-42", reading);

    verify(reader).decline(eq("ABC-42"), eq(AcceptanceVerdict.AGAIN), any(), any());
  }
}
