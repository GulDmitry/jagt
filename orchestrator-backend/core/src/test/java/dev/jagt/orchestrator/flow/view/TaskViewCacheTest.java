package dev.jagt.orchestrator.flow.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.FlowRules;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.review.AutoReviewWatch;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class TaskViewCacheTest {

  private final FlowRules rules = new FlowRules(new TaskChart(Composition.builtIn()));

  @Test
  @Tag("scenario:cold-prompts/a-question-waits-while-the-session-is-warm")
  void carriesWhenTheCacheGoesColdWhereTheMoveIsTheHumans() {
    TaskView view =
        TaskView.of(
                rules,
                "ABC-1",
                TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING).build(),
                RoundState.of(AgentReport.PLAIN, false),
                AutoReviewWatch.none(),
                Map.of("proj", "dev"))
            .withCache(Session.defaults().withMovedAt(1_000), Duration.ofHours(1));

    assertThat(view.cache().coldAt()).isEqualTo(3_601_000);
  }

  @Test
  @Tag("scenario:cold-prompts/no-cache-line-without-a-human-move-or-a-lifetime")
  void carriesNoColdTimeWhereTheAgentHoldsTheMove() {
    TaskView view =
        TaskView.of(
                rules,
                "ABC-1",
                TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build(),
                RoundState.of(AgentReport.PLAIN, false),
                AutoReviewWatch.none(),
                Map.of("proj", "dev"))
            .withCache(Session.defaults().withMovedAt(1_000), Duration.ofHours(1));

    assertThat(view.cache().coldAt()).isZero();
  }
}
