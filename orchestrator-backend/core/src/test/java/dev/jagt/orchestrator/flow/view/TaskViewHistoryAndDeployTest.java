package dev.jagt.orchestrator.flow.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.Checkers;
import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.FlowRules;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.task.TaskState;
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

  private final Deployment apiLandedWebWait =
      new Deployment(
          1,
          List.of(
              Deployment.Target.of("api", "dev").withMerge("abc1234"),
              Deployment.Target.of("web", "dev")),
          1,
          null);

  @Test
  void theHistorySaysEachStatusInTheBoardsWords() {
    TaskState started = TaskState.builder("api", "/api-wt", TaskStatus.NEW).alias("a1").build();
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
            TaskState.builder(
                    List.of(
                        TaskRepo.of("api", "/api-wt").withRemoteUrl("git@host:g/api.git"),
                        new TaskRepo(
                            "web",
                            "/web-wt",
                            "git@host:g/web.git",
                            "https://host/web/-/merge_requests/2")),
                    TaskStatus.CI_POLLING)
                .alias("a1")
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
            TaskState.builder("proj", "/wt", TaskStatus.DONE)
                .alias("a1")
                .deployment(
                    new Deployment(
                        1,
                        List.of(Deployment.Target.of("proj", "dev").withMerge("abc1234")),
                        1,
                        null))
                .build(),
            RoundState.of(AgentReport.PLAIN, false),
            AutoReviewWatch.none(),
            Map.of("proj", "dev"));

    assertThat(view.deployed()).isTrue();
  }

  @Test
  void namesTheCheckerThatPassedTheLiveDeployInTheStatus() {
    TaskState passed =
        TaskState.builder("proj", "/wt", TaskStatus.DEPLOYED)
            .alias("a1")
            .deployment(
                new Deployment(
                    1, List.of(Deployment.Target.of("proj", "dev").withMerge("abc1234")), 1, null))
            .build()
            .withRole("acceptance", RoleRecord.defaults().withPassed("proj@abc1234"));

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
        TaskState.builder("proj", "/wt", TaskStatus.REVERTED)
            .alias("a1")
            .deployment(
                new Deployment(
                    1,
                    List.of(
                        Deployment.Target.of("proj", "dev")
                            .withMerge("abc1234")
                            .withReverted("def5678")),
                    1,
                    null))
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
            TaskState.builder("proj", "/wt", TaskStatus.DEPLOYED)
                .alias("a1")
                .mrUrl("https://host/mr/1")
                .deployment(
                    new Deployment(
                        1,
                        List.of(Deployment.Target.of("proj", "dev").withMerge("abc1234")),
                        1,
                        null))
                .build(),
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
            TaskState.builder(
                    List.of(TaskRepo.of("api", "/api-wt"), TaskRepo.of("web", "/web-wt")),
                    TaskStatus.APPROVED)
                .alias("a1")
                .deployment(apiLandedWebWait)
                .build(),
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
            TaskState.builder(
                    List.of(TaskRepo.of("api", "/api-wt"), TaskRepo.of("web", "/web-wt")),
                    TaskStatus.DEPLOY_CONFLICT)
                .alias("a1")
                .deployment(apiLandedWebWait)
                .build(),
            RoundState.of(AgentReport.PLAIN, false),
            AutoReviewWatch.none(),
            Map.of("api", "dev", "web", "dev"));

    assertThat(view.deployed()).isTrue();
  }
}
