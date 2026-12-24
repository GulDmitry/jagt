package dev.jagt.orchestrator.flow.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.FlowRules;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.review.AutoReviewWatch;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TaskViewRareVerbsTest {

  private final FlowRules rules = new FlowRules(new TaskChart(Composition.builtIn()));

  @Test
  void restartAgentAndShelveAreRareOnWorkingTask() {
    TaskView working =
        TaskView.of(
            rules,
            "ABC-1",
            TaskStateBuilder.of("api", "/api-wt", TaskStatus.IN_PROGRESS).build(),
            RoundState.of(AgentReport.PLAIN, false),
            AutoReviewWatch.none(),
            Map.of("api", "dev"));

    assertThat(working.actions())
        .filteredOn(action -> action.placement().rare())
        .extracting(TaskView.ActionView::id)
        .containsExactlyInAnyOrder("respawn", "shelve");
  }

  @Test
  void restartAgentRevertAndShelveAreRareOnDeployedTask() {
    TaskView deployed =
        TaskView.of(
            rules,
            "ABC-1",
            TaskStateBuilder.of("api", "/api-wt", TaskStatus.DEPLOYED).build(),
            RoundState.of(AgentReport.PLAIN, false),
            AutoReviewWatch.none(),
            Map.of("api", "dev"));

    assertThat(deployed.actions())
        .filteredOn(action -> action.placement().rare())
        .extracting(TaskView.ActionView::id)
        .containsExactlyInAnyOrder("respawn", "revert", "shelve");
  }
}
