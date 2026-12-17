package dev.jagt.orchestrator.flow.view;

import static dev.jagt.orchestrator.flow.view.TestApiLandedTaskBuilder.apiLandedTask;
import static dev.jagt.orchestrator.flow.view.TestSharedBranchTaskBuilder.sharedBranchTask;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.Checkers;
import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.FlowRules;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.review.AutoReviewWatch;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.RoleRecord;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TaskViewHistoryAndDeployTest {

  private final FlowRules rules = new FlowRules(new TaskChart(Composition.builtIn()));

  @Test
  void theHistorySaysEachStatusInTheBoardsWords() {
    TaskState started =
        TaskStateBuilder.of("api", "/api-wt", TaskStatus.NEW).ticket(tb -> tb.alias("a1")).build();
    TaskView view =
        TaskView.of(
            rules,
            "ABC-1",
            started.withStatus(TaskStatus.IN_PROGRESS, "working", 2_000),
            RoundState.of(AgentReport.PLAIN, false),
            AutoReviewWatch.none(),
            Map.of("api", "dev"));

    assertThat(view.history()).extracting(TaskView.Step::label).endsWith("agent working");
  }

  @Test
  void offersSweepAsSoonAsAnyRepositoryHasRequestOpen() {
    TaskView view =
        TaskView.of(
            rules,
            "ABC-1",
            TaskStateBuilder.of(null, null, TaskStatus.CI_POLLING)
                .repos(
                    List.of(
                        TaskRepo.of("api", "/api-wt").withRemoteUrl("git@host:g/api.git"),
                        new TaskRepo(
                            "web",
                            "/web-wt",
                            "git@host:g/web.git",
                            "https://host/web/-/merge_requests/2")))
                .ticket(tb -> tb.alias("a1"))
                .build(),
            RoundState.of(AgentReport.PLAIN, false),
            AutoReviewWatch.none(),
            Map.of("api", "dev", "web", "dev"));

    assertThat(view.actions()).extracting(TaskView.ActionView::id).contains("sweep");
    assertThat(view.actions())
        .filteredOn(action -> "sweep".equals(action.id()))
        .singleElement()
        .extracting(TaskView.ActionView::group)
        .isEqualTo("flow");
  }

  @Test
  void marksTaskWhoseWorkIsOnSharedBranchAfterTheDeployStatusHasMovedOn() {
    TaskView view =
        TaskView.of(
            rules,
            "ABC-1",
            sharedBranchTask(TaskStatus.DONE).build(),
            RoundState.of(AgentReport.PLAIN, false),
            AutoReviewWatch.none(),
            Map.of("proj", "dev"));

    assertThat(view.deployed()).isTrue();
  }

  @Test
  void namesTheCheckerThatPassedTheLiveDeployInTheStatus() {
    TaskState passed =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED)
            .ticket(tb -> tb.alias("a1"))
            .work(wb ->
                wb.deployment(
                    new Deployment(
                        1,
                        List.of(Deployment.Target.of("proj", "dev").withMerge("abc1234")),
                        1,
                        null)))
            .build()
            .withWork(
                w -> w.withRole("acceptance", RoleRecord.defaults().withPassed("proj@abc1234")));

    TaskView view =
        TaskView.of(
            rules,
            "ABC-1",
            passed,
            RoundState.of(passed.standing().report(), false)
                .withCheckers(new Checkers(new TaskChart(Composition.builtIn())).of(passed)),
            AutoReviewWatch.none(),
            Map.of("proj", "dev"));

    assertThat(view.statusLabel()).isEqualTo("accepted");
  }

  @Test
  void takesTheMarkOffOnceTheRevertHasForgottenTheMergeCommit() {
    TaskState reverted =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.REVERTED)
            .ticket(tb -> tb.alias("a1"))
            .work(wb ->
                wb.deployment(
                    new Deployment(
                        1,
                        List.of(
                            Deployment.Target.of("proj", "dev")
                                .withMerge("abc1234")
                                .withReverted("def5678")),
                        1,
                        null)))
            .build();

    TaskView view =
        TaskView.of(
            rules,
            "ABC-1",
            reverted,
            RoundState.of(reverted.standing().report(), false),
            AutoReviewWatch.none(),
            Map.of("proj", "dev"));

    assertThat(view.deployed()).isFalse();
  }

  @Test
  void marksTheDeployVerbAsRepeatWhileItsLastRunIsStillLive() {
    TaskView view =
        TaskView.of(
            rules,
            "ABC-1",
            sharedBranchTask(TaskStatus.DEPLOYED).withMrUrl("https://host/mr/1").build(),
            RoundState.of(AgentReport.PLAIN, false),
            AutoReviewWatch.none(),
            Map.of("proj", "dev"));

    assertThat(view.actions())
        .filteredOn(action -> "deploy".equals(action.id()))
        .singleElement()
        .extracting(TaskView.ActionView::again)
        .isEqualTo(true);
  }

  @Test
  void offersTheRevertOnCardWhoseDeployBrokeOffAfterRepositoryLanded() {
    TaskView view =
        TaskView.of(
            rules,
            "ABC-1",
            apiLandedTask(TaskStatus.APPROVED).build(),
            RoundState.of(AgentReport.PLAIN, false),
            AutoReviewWatch.none(),
            Map.of("api", "dev", "web", "dev"));

    assertThat(view.actions()).extracting(TaskView.ActionView::id).contains("revert");
  }

  @Test
  void marksMultiRepoTaskAsSoonAsOneRepositoryHasLanded() {
    TaskView view =
        TaskView.of(
            rules,
            "ABC-1",
            apiLandedTask(TaskStatus.DEPLOY_CONFLICT).build(),
            RoundState.of(AgentReport.PLAIN, false),
            AutoReviewWatch.none(),
            Map.of("api", "dev", "web", "dev"));

    assertThat(view.deployed()).isTrue();
  }
}
