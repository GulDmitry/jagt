package dev.jagt.orchestrator.flow.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.FlowRules;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.review.AutoReviewWatch;
import dev.jagt.orchestrator.task.stop.RefusalKind;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TaskViewMasterRefusalsTest {

  private final FlowRules rules = new FlowRules(new TaskChart(Composition.builtIn()));

  @Test
  void countsOnlyTheMasterReadCallsTheReadGateRefused() {
    TaskView view =
        TaskView.of(
            rules,
            "ABC-1",
            TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
                .build()
                .withGate(g -> g.refused(RefusalKind.READ_GATE, 3))
                .withGate(g -> g.refused(RefusalKind.SESSION_LINE, 5)),
            RoundState.of(AgentReport.PLAIN, false),
            AutoReviewWatch.none(),
            Map.of("proj", "dev"));

    assertThat(view.identity().masterRefusals()).isEqualTo(3);
  }

  @Test
  void countsNoMasterRefusalForTaskNoReadWasRefusedFor() {
    TaskView view =
        TaskView.of(
            rules,
            "ABC-1",
            TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build(),
            RoundState.of(AgentReport.PLAIN, false),
            AutoReviewWatch.none(),
            Map.of("proj", "dev"));

    assertThat(view.identity().masterRefusals()).isZero();
  }
}
