package dev.jagt.orchestrator.job.checker;

import static dev.jagt.orchestrator.job.checker.TestAnswerBuilder.answer;
import static dev.jagt.orchestrator.job.checker.TestDeclinedDeployBuilder.declinedDeploy;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.task.acceptance.AcceptanceDecline;
import dev.jagt.orchestrator.task.acceptance.AcceptanceEnding;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CheckerDeclineJobStandingTest {

  @TempDir private Path root;
  private CheckerDeclineWorldModel world;

  @BeforeEach
  void anAcceptanceRoleWatchingOneEnvironment() {
    world = CheckerDeclineWorldModel.anAcceptanceRoleWatchingOneEnvironment(root);
  }

  @Test
  void theJobIsKnownByItsRoleAndDescribedOnTheBoard() {
    assertThat(world.job().id()).isEqualTo("acceptance-decline");
    assertThat(world.job().describe()).isNotBlank();
  }

  @Test
  void watchesOnlyTheNoChangesReply() {
    assertThat(world.job().watch().reports()).containsExactly(AgentReport.NO_CHANGES);
  }

  @Test
  void readsNothingWhereTheSessionRepliedAtTheMomentTheRoundWasPut() {
    world.records().put("ABC-42", "digest", "proj@0123456789abcdef", AcceptanceEnding.NOT_MET, "");

    world.job().run("ABC-42", declinedDeploy().withReportedAt(new FakeClock().millis()).build());

    verify(world.reader(), never()).decline(any(), any(), any(), any());
  }

  @Test
  void readsNothingOfRoundPutForOtherDeploy() {
    world
        .records()
        .put("ABC-42", "another-digest", "proj@0123456789abcdef", AcceptanceEnding.NOT_MET, "");

    world
        .job()
        .run("ABC-42", declinedDeploy().withReportedAt(new FakeClock().millis() + 1000).build());

    verify(world.reader(), never()).decline(any(), any(), any(), any());
  }

  @Test
  void keepsWhatAcceptanceMadeOfTheDeclineAsTheRecordOfTheDeploy() {
    AcceptanceDecline accepted = new AcceptanceDecline("proj@0123456789abcdef", "", "");
    when(world.reader().decline(any(), any(), any(), any())).thenReturn(answer().of(accepted));
    when(world.outcomes().declined("ABC-42", accepted, false, true))
        .thenReturn(AcceptanceEnding.DECLINED);
    world.records().put("ABC-42", "digest", "proj@0123456789abcdef", AcceptanceEnding.NOT_MET, "");

    world
        .job()
        .run("ABC-42", declinedDeploy().withReportedAt(new FakeClock().millis() + 1000).build());

    assertThat(world.records().latest("ABC-42").orElseThrow().ending())
        .isEqualTo(AcceptanceEnding.DECLINED);
  }
}
