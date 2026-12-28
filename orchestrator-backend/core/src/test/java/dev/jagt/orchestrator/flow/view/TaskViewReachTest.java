package dev.jagt.orchestrator.flow.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.FlowRules;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.review.AutoReviewWatch;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class TaskViewReachTest {

  private final FlowRules rules = new FlowRules(new TaskChart(Composition.builtIn()));

  @ParameterizedTest
  @EnumSource(
      value = TaskStatus.class,
      names = {"DEPLOYED", "REVERTED"})
  void saysTheCardWaitsOnTheLostReachWhereTheNextMoveGoesThroughTheHost(TaskStatus status) {
    TaskView view =
        TaskView.of(
            rules,
            "ABC-1",
            TaskStateBuilder.of("proj", "/wt", status)
                .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("http://host/mr/1")))
                .build(),
            RoundState.of(AgentReport.PLAIN, false)
                .withReach(Facts.Reach.defaults().withWaitsOn("gh: token rejected")),
            null,
            Map.of("proj", "dev"));

    assertThat(view.detail()).isEqualTo("WAITS ON gh: token rejected");
  }

  @Test
  void saysTheShippedWorkWithoutRequestWaitsOnTheLostReachBeforeItsDeploy() {
    TaskView view =
        TaskView.of(
            rules,
            "ABC-1",
            TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING).build(),
            RoundState.of(AgentReport.PLAIN, false)
                .withRequestless(true)
                .withReach(Facts.Reach.defaults().withWaitsOn("gh: token rejected")),
            null,
            Map.of("proj", "dev"));

    assertThat(view.detail()).isEqualTo("WAITS ON gh: token rejected");
  }

  @Test
  void saysTheReadingOfChecksWaitsOnTheLostReachBeforeItsSweep() {
    TaskView view =
        TaskView.of(
            rules,
            "ABC-1",
            TaskStateBuilder.of("proj", "/wt", TaskStatus.APPROVED)
                .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("http://host/mr/1")))
                .build(),
            RoundState.of(AgentReport.PLAIN, false)
                .withReach(Facts.Reach.defaults().withWaitsOn("gh: token rejected")),
            AutoReviewWatch.windowElapsed(24),
            Map.of("proj", "dev"));

    assertThat(view.detail()).isEqualTo("WAITS ON gh: token rejected");
  }

  @Test
  void saysNothingOfTheLostReachWhereTheNextMoveDoesNotGoThroughTheHost() {
    TaskView view =
        TaskView.of(
            rules,
            "ABC-1",
            TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build(),
            RoundState.of(AgentReport.PLAIN, false)
                .withReach(Facts.Reach.defaults().withWaitsOn("gh: token rejected")),
            null,
            Map.of("proj", "dev"));

    assertThat(view.detail()).isEmpty();
  }
}
