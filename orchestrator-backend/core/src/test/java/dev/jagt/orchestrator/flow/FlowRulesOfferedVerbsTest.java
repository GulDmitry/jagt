package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.task.TaskStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class FlowRulesOfferedVerbsTest {

  private final FlowRules rules = new FlowRules(new TaskChart(Composition.builtIn()));

  @ParameterizedTest
  @EnumSource(
      value = TaskStatus.class,
      names = {"IN_PROGRESS", "REVIEW_PENDING"})
  void takesShipAsTheHumansApprovalWhileTheWorkIsStillTheAgents(TaskStatus status) {
    assertThat(rules.allows(status, TaskAction.SHIP, Facts.defaults())).isTrue();
  }

  @ParameterizedTest
  @CsvSource({"REVERTED,true", "DEPLOY_CONFLICT,true", "IN_PROGRESS,false"})
  void holdsItsLineAgainstReportOnlyWhereTheStatusFactIsTheHumans(TaskStatus status, boolean held) {
    assertThat(StatusSets.holdsItsLine(status)).isEqualTo(held);
  }

  @ParameterizedTest
  @CsvSource({"NEW,true", "IN_PROGRESS,true", "REVIEW_PENDING,true", "DONE,false"})
  void offersScenariosOnTaskThatHasNotDeployedWhereAcceptanceIsReady(
      TaskStatus status, boolean offered) {
    Facts ready = Facts.defaults().withReach(Facts.Reach.defaults().withScenarios(true));

    assertThat(rules.allows(status, TaskAction.SCENARIOS, ready)).isEqualTo(offered);
  }

  @ParameterizedTest
  @CsvSource({"NEW,false", "PLAN_PENDING,true", "IN_PROGRESS,true", "DEPLOYED,true", "DONE,false"})
  void offersRunOnStartedTaskWhereCliHasShellEscape(TaskStatus status, boolean offered) {
    Facts escaped = Facts.defaults().withReach(Facts.Reach.defaults().withShellEscape(true));

    assertThat(rules.allows(status, TaskAction.RUN, escaped)).isEqualTo(offered);
  }

  @Test
  void offersNoRunWhereTheCliHasNoShellEscape() {
    assertThat(rules.allows(TaskStatus.IN_PROGRESS, TaskAction.RUN, Facts.defaults())).isFalse();
  }

  @Test
  void offersNoScenariosWhereAcceptanceIsOffOrHoldsNoWorkspace() {
    assertThat(rules.allows(TaskStatus.IN_PROGRESS, TaskAction.SCENARIOS, Facts.defaults()))
        .isFalse();
  }

  @Test
  void offersNoScenariosOnTaskWhoseDeployIsLive() {
    Facts live =
        Facts.defaults()
            .withReach(Facts.Reach.defaults().withScenarios(true))
            .withDelivery(Facts.Delivery.defaults().withLiveDeploy(true));

    assertThat(rules.allows(TaskStatus.DEPLOYED, TaskAction.SCENARIOS, live)).isFalse();
  }

  @ParameterizedTest
  @CsvSource({"SHIPPING,true", "DEPLOY_CONFLICT,true", "IN_PROGRESS,false"})
  void awaitsAnInstructionOnlyWhereJagtRelayedOne(TaskStatus status, boolean awaits) {
    assertThat(HandOverStatuses.awaitsItsInstruction(status)).isEqualTo(awaits);
  }

  @Test
  void offersApprovePlanAtPendingPlanAndAtNoOtherStatus() {
    Facts facts = Facts.defaults();

    assertThat(rules.allowed(TaskStatus.PLAN_PENDING, facts)).contains(TaskAction.APPROVE_PLAN);
    assertThat(
            java.util.Arrays.stream(TaskStatus.values())
                .filter(status -> status != TaskStatus.PLAN_PENDING)
                .filter(status -> rules.allows(status, TaskAction.APPROVE_PLAN, facts)))
        .isEmpty();
  }
}
