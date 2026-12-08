package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.task.TaskStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class FlowRulesStatusPredicatesTest {

  private final FlowRules rules = new FlowRules(new TaskChart(Composition.builtIn()));

  @ParameterizedTest
  @CsvSource({"PLAN_PENDING,true", "REVIEW_PENDING,false"})
  void holdsPlanOnlyWhilePlanPending(TaskStatus status, boolean holds) {
    assertThat(StageStatuses.holdsPlan(status)).isEqualTo(holds);
  }

  @ParameterizedTest
  @CsvSource({"DEPLOY_CONFLICT,true", "DEPLOYED,false"})
  void conflictsInTheDeployWorktreeOnlyOnceDeployConflict(TaskStatus status, boolean conflicted) {
    assertThat(StageStatuses.deployConflicted(status)).isEqualTo(conflicted);
  }

  @ParameterizedTest
  @CsvSource({"APPROVED,true,false", "REVIEWED,false,true", "CI_FAILED,false,false"})
  void tellsAnApprovedReadFromReviewedOne(TaskStatus read, boolean approved, boolean reviewed) {
    assertThat(StatusSets.approved(read)).isEqualTo(approved);
    assertThat(StatusSets.reviewed(read)).isEqualTo(reviewed);
  }

  @Test
  void mentionsAnActionTheTableHasRuleFor() {
    assertThat(FlowRules.mentions(TaskAction.DEPLOY)).isTrue();
  }

  @Test
  void leadsToEveryStatusAnActionCanEndIn() {
    assertThat(rules.targets())
        .contains(TaskStatus.DEPLOYED, TaskStatus.DEPLOY_CONFLICT, TaskStatus.REVERTED);
  }

  @Test
  void redirectsOnlyVerifying() {
    assertThat(rules.redirects()).containsExactly(TaskStatus.VERIFYING);
  }
}
