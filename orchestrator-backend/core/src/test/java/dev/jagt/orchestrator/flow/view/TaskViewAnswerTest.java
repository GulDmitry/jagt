package dev.jagt.orchestrator.flow.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.FlowRules;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.NoteChoices;
import dev.jagt.orchestrator.task.review.AutoReviewWatch;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class TaskViewAnswerTest {

  private final FlowRules rules = new FlowRules(new TaskChart(Composition.builtIn()));

  @Test
  @Tag("scenario:board-workspace/options-stand-as-chips-under-the-question")
  void carriesTheOptionsAndThePickWhereTheMoveIsTheHumans() {
    TaskView view =
        TaskView.of(
                rules,
                "ABC-1",
                TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING).build(),
                RoundState.of(AgentReport.PLAIN, false),
                AutoReviewWatch.none(),
                Map.of("proj", "dev"))
            .withChoices(new NoteChoices(List.of("3", "5"), "5"));

    assertThat(view.live().options()).containsExactly("3", "5");
    assertThat(view.live().pick()).isEqualTo("5");
  }

  @Test
  @Tag("scenario:board-workspace/the-message-line-stands-under-the-question")
  void marksTheViewAskingWhereTheSessionQuestionsTheHuman() {
    TaskView asked =
        TaskView.of(
            rules,
            "ABC-1",
            TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
                .standing(sb -> sb.report(AgentReport.QUESTION))
                .build(),
            RoundState.of(AgentReport.QUESTION, false),
            AutoReviewWatch.none(),
            Map.of("proj", "dev"));
    TaskView working =
        TaskView.of(
            rules,
            "ABC-1",
            TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build(),
            RoundState.of(AgentReport.PLAIN, false),
            AutoReviewWatch.none(),
            Map.of("proj", "dev"));

    assertThat(asked.live().asking()).isTrue();
    assertThat(working.live().asking()).isFalse();
  }

  @Test
  @Tag("scenario:board-workspace/options-stand-as-chips-under-the-question")
  void carriesNoOptionsWhereTheAgentHoldsTheMove() {
    TaskView view =
        TaskView.of(
                rules,
                "ABC-1",
                TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build(),
                RoundState.of(AgentReport.PLAIN, false),
                AutoReviewWatch.none(),
                Map.of("proj", "dev"))
            .withChoices(new NoteChoices(List.of("3", "5"), "5"));

    assertThat(view.live().options()).isEmpty();
  }
}
