package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.task.TaskStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class FlowRulesRepositoryVerbsTest {

  private final FlowRules rules = new FlowRules(new TaskChart(Composition.builtIn()));

  @ParameterizedTest
  @EnumSource(value = TaskStatus.class, names = "DONE", mode = EnumSource.Mode.EXCLUDE)
  void offersAddRepoOnlyWhileSessionsRequestForRepositoryStands(TaskStatus status) {
    assertThat(
            rules.allows(
                status,
                TaskAction.ADD_REPO,
                Facts.defaults().withWorkspace(Facts.Workspace.defaults().withRepoRequested(true))))
        .isTrue();
    assertThat(rules.allows(status, TaskAction.ADD_REPO, Facts.defaults())).isFalse();
  }

  @Test
  void offersNoAddRepoOnClosedTask() {
    assertThat(
            rules.allows(
                TaskStatus.DONE,
                TaskAction.ADD_REPO,
                Facts.defaults().withWorkspace(Facts.Workspace.defaults().withRepoRequested(true))))
        .isFalse();
  }

  @ParameterizedTest
  @EnumSource(
      value = TaskStatus.class,
      names = {"NEW", "IN_PROGRESS", "REVIEW_PENDING", "CI_FAILED"})
  void putsTaskBackToWorkOnceItsSessionIsToldWhereTheNewRepositoryIs(TaskStatus status) {
    assertThat(rules.next(status, TaskAction.ADD_REPO, Outcome.Kind.RELAYED))
        .contains(TaskStatus.IN_PROGRESS);
  }

  @ParameterizedTest
  @EnumSource(
      value = TaskStatus.class,
      names = {"PLAN_PENDING", "DEPLOYED", "DEPLOY_CONFLICT", "REVERTED"})
  void leavesStatusHumanOwnsWhereItIsWhenRepositoryIsAdded(TaskStatus status) {
    assertThat(rules.next(status, TaskAction.ADD_REPO, Outcome.Kind.RELAYED)).isEmpty();
  }

  @ParameterizedTest
  @EnumSource(
      value = TaskStatus.class,
      names = {"NEW", "DEPLOY_CONFLICT", "DONE"},
      mode = EnumSource.Mode.EXCLUDE)
  void offersRemoveRepoOnlyWhereTheTaskHoldsSeveralRepositories(TaskStatus status) {
    assertThat(
            rules.allows(
                status,
                TaskAction.REMOVE_REPO,
                Facts.defaults().withWorkspace(Facts.Workspace.defaults().withSeveralRepos(true))))
        .isTrue();
    assertThat(
            rules.allows(
                status,
                TaskAction.REMOVE_REPO,
                Facts.defaults().withWorkspace(Facts.Workspace.defaults().withSeveralRepos(false))))
        .isFalse();
  }

  @ParameterizedTest
  @EnumSource(
      value = TaskStatus.class,
      names = {"NEW", "DEPLOY_CONFLICT", "DONE"})
  void offersNoRemoveRepoWhereRepositoryCannotLeave(TaskStatus status) {
    assertThat(
            rules.allows(
                status,
                TaskAction.REMOVE_REPO,
                Facts.defaults().withWorkspace(Facts.Workspace.defaults().withSeveralRepos(true))))
        .isFalse();
  }

  @ParameterizedTest
  @EnumSource(
      value = TaskStatus.class,
      names = {"IN_PROGRESS", "REVIEW_PENDING", "REVIEWED", "DEPLOYED"})
  void leavesTheStatusWhereItIsWhenRepositoryIsRemoved(TaskStatus status) {
    assertThat(rules.next(status, TaskAction.REMOVE_REPO, Outcome.Kind.RELAYED)).contains(status);
  }
}
