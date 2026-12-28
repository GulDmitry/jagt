package dev.jagt.orchestrator.job.checker;

import static dev.jagt.orchestrator.job.checker.TestAnswerBuilder.answer;
import static dev.jagt.orchestrator.job.checker.TestCheckerCheckJobBuilder.checkerCheckJob;
import static dev.jagt.orchestrator.job.checker.TestDeclinedDeployBuilder.declinedDeploy;
import static dev.jagt.orchestrator.job.checker.TestTaskReducerBuilder.taskReducer;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.acceptance.AcceptanceDecline;
import dev.jagt.orchestrator.task.acceptance.AcceptanceEnding;
import dev.jagt.orchestrator.task.acceptance.AcceptanceVerdict;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CheckerDeclineJobTest {

  @TempDir private Path root;
  private ConfigService config;
  private CheckerReads reader;
  private CheckerOutcomes outcomes;
  private CheckerRecords records;
  private CheckerDeclineJob job;

  @BeforeEach
  void anAcceptanceRoleWatchingOneEnvironment() {
    CheckerDeclineWorldModel world =
        CheckerDeclineWorldModel.anAcceptanceRoleWatchingOneEnvironment(root);
    config = world.config();
    reader = world.reader();
    outcomes = world.outcomes();
    records = world.records();
    job = world.job();
  }

  @Test
  void readsTheSessionsReasonBackToAcceptanceOnceItRepliedToTheRound() {
    AcceptanceDecline accepted = new AcceptanceDecline("proj@0123456789abcdef", "", "");
    when(reader.decline(any(), any(), any(), any())).thenReturn(answer().of(accepted));
    records.put("ABC-42", "digest", "proj@0123456789abcdef", AcceptanceEnding.NOT_MET, "");

    job.run("ABC-42", declinedDeploy().withReportedAt(new FakeClock().millis() + 1000).build());

    verify(outcomes).declined(eq("ABC-42"), eq(accepted), eq(false), eq(true));
  }

  @Test
  void readsNothingBeforeTheSessionRepliedToTheRound() {
    records.put("ABC-42", "digest", "proj@0123456789abcdef", AcceptanceEnding.NOT_MET, "");

    job.run("ABC-42", declinedDeploy().withReportedAt(1).build());

    verify(reader, never()).decline(any(), any(), any(), any());
  }

  @Test
  void readsNothingOnceTheDisputeWentToTheHuman() {
    records.put("ABC-42", "digest", "proj@0123456789abcdef", AcceptanceEnding.ESCALATED, "");

    job.run("ABC-42", declinedDeploy().withReportedAt(new FakeClock().millis() + 1000).build());

    verify(reader, never()).decline(any(), any(), any(), any());
  }

  @Test
  void marksTheSecondReadAsAnotherDisputeWhereOneStandsAlready() {
    AcceptanceDecline disputed =
        new AcceptanceDecline("proj@0123456789abcdef", "", "still unsorted");
    when(reader.decline(any(), any(), any(), any())).thenReturn(answer().of(disputed));
    records.put("ABC-42", "digest", "proj@0123456789abcdef", AcceptanceEnding.DISPUTED, "");

    job.run("ABC-42", declinedDeploy().withReportedAt(new FakeClock().millis() + 1000).build());

    verify(outcomes).declined(eq("ABC-42"), eq(disputed), eq(true), eq(true));
  }

  @Test
  void readsTheSecondDisputeAsNotKeptWhereMineNamesNoAccept() {
    AcceptanceDecline disputed =
        new AcceptanceDecline("proj@0123456789abcdef", "", "still unsorted");
    when(reader.decline(any(), any(), any(), any())).thenReturn(answer().of(disputed));
    when(config.load())
        .thenReturn(
            checkerCheckJob()
                .config()
                .withArbiter(
                    new ConfigFile.ArbiterConfig("act", null, null, List.of("answer"), null)));
    records.put("ABC-42", "digest", "proj@0123456789abcdef", AcceptanceEnding.DISPUTED, "");

    job.run("ABC-42", declinedDeploy().withReportedAt(new FakeClock().millis() + 1000).build());

    verify(outcomes).declined(eq("ABC-42"), eq(disputed), eq(true), eq(false));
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
                declinedDeploy().withReportedAt(new FakeClock().millis() + 1000).build(),
                "decline",
                "digest",
                "",
                1);

    job.run("ABC-42", reading);

    verify(reader).decline(eq("ABC-42"), eq(AcceptanceVerdict.AGAIN), any(), any());
  }
}
