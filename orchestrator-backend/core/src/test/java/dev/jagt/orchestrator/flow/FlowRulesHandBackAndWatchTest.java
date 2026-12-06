package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.deploy.Pipeline;
import dev.jagt.orchestrator.flow.deploy.RedCause;
import dev.jagt.orchestrator.task.TaskStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class FlowRulesHandBackAndWatchTest {

  private final FlowRules rules = new FlowRules(new TaskChart(Composition.builtIn()));

  @ParameterizedTest
  @CsvSource({"RUNNING", "UNKNOWN", "NONE"})
  void leavesCleanRoundWhoseChecksAreNotGreenWhereItIs(Pipeline checks) {
    assertThat(FlowRules.readReview(false, false, checks, RedCause.CODE, false)).isEmpty();
  }

  @Test
  void handsVerifiedRoundToTheHumanAndFailedOneBackToItsSession() {
    assertThat(rules.verified(true)).isEqualTo(TaskStatus.REVIEW_PENDING);
    assertThat(rules.verified(false)).isEqualTo(TaskStatus.IN_PROGRESS);
  }

  @Test
  void putsSessionHandedWorkBackAtWorkAndResumedRequestOnItsChecks() {
    assertThat(FlowRules.relayed()).isEqualTo(TaskStatus.IN_PROGRESS);
    assertThat(FlowRules.resumedOnRequest()).isEqualTo(TaskStatus.CI_POLLING);
  }

  @ParameterizedTest
  @CsvSource({
    "NEW,true",
    "IN_PROGRESS,true",
    "SHIPPING,true",
    "REVIEW_PENDING,false",
    "CI_POLLING,false"
  })
  void watchesTheAgentOnlyWhereItIsExpectedToAct(TaskStatus status, boolean watched) {
    assertThat(FlowRules.watched(status)).isEqualTo(watched);
  }

  @ParameterizedTest
  @CsvSource({"REVIEW_PENDING,true", "CI_FAILED,true", "IN_PROGRESS,false", "CI_POLLING,false"})
  void handsBackOnlyWithReviewPendingOrFailedChecks(TaskStatus status, boolean handsBack) {
    assertThat(FlowRules.handsBack(status)).isEqualTo(handsBack);
  }

  @ParameterizedTest
  @CsvSource({
    "VERIFYING,true",
    "PLAN_PENDING,true",
    "REVIEW_PENDING,true",
    "IN_PROGRESS,false",
    "CI_FAILED,false"
  })
  void headsHandBackForTheMasterOnceItIsVerifyingOrWaitingToBeRead(
      TaskStatus status, boolean headed) {
    assertThat(FlowRules.headedForTheArbiter(status)).isEqualTo(headed);
  }

  @ParameterizedTest
  @CsvSource({"REVIEWED,true", "APPROVED,true", "CI_POLLING,false", "DEPLOYED,false"})
  void letsTheMasterDeployOnlyRequestWaitingForOne(TaskStatus status, boolean deployed) {
    assertThat(FlowRules.awaitsApproval(status)).isEqualTo(deployed);
  }

  @ParameterizedTest
  @CsvSource({"DEPLOYED,true", "APPROVED,false"})
  void checksWhereItLandedOnlyOnceDeployed(TaskStatus status, boolean checked) {
    assertThat(FlowRules.checkedWhereItLanded(status)).isEqualTo(checked);
  }
}
