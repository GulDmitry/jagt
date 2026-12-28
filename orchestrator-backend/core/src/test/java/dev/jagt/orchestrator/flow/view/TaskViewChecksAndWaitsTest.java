package dev.jagt.orchestrator.flow.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.CheckerPhase;
import dev.jagt.orchestrator.flow.Checkers;
import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.FlowRules;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.flow.deploy.Pipeline;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.deploy.InfraRetry;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.review.AutoReviewWatch;
import dev.jagt.orchestrator.task.session.Wake;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.RoleRecord;
import dev.jagt.orchestrator.task.turn.Step;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class TaskViewChecksAndWaitsTest {

  private final FlowRules rules = new FlowRules(new TaskChart(Composition.builtIn()));

  @Test
  void carriesNoStopWhereJagtStoppedNothing() {
    TaskView view =
        TaskView.of(
            rules,
            "ABC-42",
            TaskStateBuilder.of("api", "/wt", TaskStatus.CI_POLLING).build(),
            RoundState.of(AgentReport.PLAIN, false),
            AutoReviewWatch.none(),
            Map.of("api", "dev"));

    assertThat(view.stop()).isNull();
  }

  @ParameterizedTest
  @CsvSource({"none, lint", "success, "})
  void listsTheChecksNobodyRanOnlyWhileNoGreenPipelineReadCoversThem(
      String pipeline, String listed) {
    TaskView view =
        TaskView.of(
            rules,
            "ABC-1",
            TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEWED)
                .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("http://host/mr/1")))
                .build()
                .withChecks(c ->
                    c.toBuilder().pipelineStatus(pipeline).unverified(List.of("lint")).build()),
            RoundState.of(AgentReport.PLAIN, false),
            AutoReviewWatch.none(),
            Map.of("proj", "dev"));

    assertThat(view.asking().unverified()).isEqualTo(listed == null ? List.of() : List.of(listed));
  }

  @Test
  void keepsDeployedStatusWhereTheAcceptanceCheckerPassedItsLiveTips() {
    Deployment.Target merged = Deployment.Target.of("proj", "dev").withMerge("0123456789abcdef");
    TaskState deployed =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED)
            .work(wb ->
                wb.deployment(new Deployment(1, List.of(merged), 1, "next"))
                    .roles(
                        Map.of(
                            Checkers.ACCEPTANCE,
                            RoleRecord.defaults().withPassed("proj@0123456789abcdef"))))
            .build();

    TaskView view =
        TaskView.of(
            rules,
            "ABC-1",
            deployed,
            RoundState.NONE.withCheckers(Map.of(Checkers.ACCEPTANCE, CheckerPhase.PASSED)),
            AutoReviewWatch.none(),
            Map.of("proj", "dev"));

    assertThat(view.statusLabel()).isEqualTo(TaskStatus.DEPLOYED.label());
  }

  @Test
  void labelsDeployedTaskByItsStatusWhereNoCheckerPassedItsLiveTips() {
    TaskState deployed = TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED).build();

    TaskView view =
        TaskView.of(
            rules,
            "ABC-1",
            deployed,
            RoundState.NONE.withCheckers(Map.of(Checkers.ACCEPTANCE, CheckerPhase.NONE)),
            AutoReviewWatch.none(),
            Map.of("proj", "dev"));

    assertThat(view.statusLabel()).isEqualTo(TaskStatus.DEPLOYED.label());
  }

  @Test
  void showsRedWhoseRetryIsArmedAsRunningWithWhatItWaitsOn() {
    InfraRetry retry =
        InfraRetry.armed(
            36_000_000,
            "shop",
            "https://host.invalid/p/1",
            "unit-tests",
            "runner_system_failure",
            1,
            3);
    TaskView view =
        TaskView.of(
            rules,
            "ABC-1",
            TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
                .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("http://host/mr/1")))
                .build()
                .withChecks(c ->
                    c.toBuilder().pipelineStatus("failed").infraRetries(List.of(retry)).build()),
            RoundState.of(AgentReport.PLAIN, false),
            AutoReviewWatch.none(),
            Map.of("proj", "dev"));

    assertThat(view.pipeline()).isEqualTo(Pipeline.RUNNING);
    assertThat(view.pipelineSaid())
        .isEqualTo("runner_system_failure: unit-tests · retry 1/3 at 10:00 UTC");
  }

  @Test
  void showsRedWithNoRetryArmedAsRed() {
    TaskView view =
        TaskView.of(
            rules,
            "ABC-1",
            TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_FAILED)
                .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("http://host/mr/1")))
                .build()
                .withChecks(c -> c.toBuilder().pipelineStatus("failed").build()),
            RoundState.of(AgentReport.PLAIN, false),
            AutoReviewWatch.none(),
            Map.of("proj", "dev"));

    assertThat(view.pipeline()).isEqualTo(Pipeline.RED);
    assertThat(view.pipelineSaid()).isEqualTo("failed");
  }

  @Test
  void namesWhatTheSessionWaitsOnAndWhenJagtNextSaysSo() {
    TaskState waiting =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .standing(sb -> sb.message("db down: ping db.internal").report(AgentReport.WAIT))
            .build();
    waiting =
        waiting.withWork(
            w -> w.withMark(Wake.MARK, new Wake(0, 36_000_000, Step.WAIT_OVER).mark()));

    TaskView view =
        TaskView.of(
            rules,
            "ABC-1",
            waiting,
            RoundState.of(waiting.standing().report(), false),
            AutoReviewWatch.none(),
            Map.of("proj", "dev"));

    assertThat(view.waiting()).isEqualTo("db down: ping db.internal\nnext try 10:00 UTC");
  }

  @Test
  void saysNothingOfWaitForSessionThatDoesNotWait() {
    TaskView view =
        TaskView.of(
            rules,
            "ABC-1",
            TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build(),
            RoundState.of(AgentReport.PLAIN, false),
            AutoReviewWatch.none(),
            Map.of("proj", "dev"));

    assertThat(view.waiting()).isNull();
  }

  @Test
  void namesReviewedTaskMergedWhenEveryRequestOfItIs() {
    TaskState merged =
        TaskStateBuilder.of("api", "/wt", TaskStatus.REVIEWED)
            .repos(
                List.of(TaskRepo.of("api", "/wt").withMrUrl("https://host/x/-/merge_requests/1")))
            .build()
            .withRepos(r -> r.withMerged("api", true));

    TaskView view =
        TaskView.of(
            rules, "ABC-42", merged, RoundState.NONE, AutoReviewWatch.none(), Map.of("api", "dev"));

    assertThat(view.statusLabel()).isEqualTo("merged");
  }

  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  void approvePlanHoverNamesWhichPlanWaits(boolean laterPlan) {
    TaskView view =
        TaskView.of(
            rules,
            "ABC-1",
            TaskStateBuilder.of("api", "/wt", TaskStatus.PLAN_PENDING)
                .gate(gb -> gb.planApproved(laterPlan))
                .build(),
            RoundState.of(AgentReport.PLAIN, false),
            AutoReviewWatch.none(),
            Map.of("api", "dev"));

    assertThat(view.actions())
        .filteredOn(action -> "approve-plan".equals(action.id()))
        .extracting(TaskView.ActionView::hint)
        .singleElement()
        .asString()
        .startsWith(laterPlan ? "a later plan waits" : "the first plan waits");
  }
}
