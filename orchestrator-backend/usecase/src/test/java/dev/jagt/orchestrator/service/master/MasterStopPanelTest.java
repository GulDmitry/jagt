package dev.jagt.orchestrator.service.master;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.assistant.RoundReviewer.Finding;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Judgement;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Press;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Verdict;
import dev.jagt.orchestrator.service.ConfigFile.ArbiterConfig;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class MasterStopPanelTest {

  private final ChargedReviews reviews = mock(ChargedReviews.class);
  private final MasterBriefs briefs = mock(MasterBriefs.class);
  private final MasterStopPanel panel = new MasterStopPanel(reviews, briefs);
  private final ArbiterConfig config = ArbiterConfig.defaults();
  private final TaskState stopped =
      TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
          .work(wb -> wb.stop(new TaskStop(TaskStop.Trigger.ROUNDS, 5, "verify sent 3 rounds")))
          .build();

  @Test
  void answersWithWhatTheMastersFirstFindingSays() {
    when(briefs.master("ABC-1", config)).thenReturn(Optional.of("the brief"));
    Finding said = new Finding("", "lift: each round answered a new report", "", "", "", "");
    when(reviews.review(eq("ABC-1"), any()))
        .thenReturn(new Judgement("", Verdict.READY, List.of(said), "", List.of(), "", Press.NONE));

    Optional<MasterStopAnswer> answer = panel.ask("ABC-1", stopped, config);

    assertThat(answer)
        .contains(
            new MasterStopAnswer(MasterStopAnswer.Kind.LIFT, "each round answered a new report"));
    verify(reviews).review(eq("ABC-1"), any());
  }

  @Test
  void asksAgainWhereTheFirstAnswerIsNoVerbAndTakesTheSecond() {
    when(briefs.master("ABC-1", config)).thenReturn(Optional.of("the brief"));
    Finding unclear = new Finding("", "I would lift it", "", "", "", "");
    Finding lift = new Finding("", "lift: the work moved", "", "", "", "");
    when(reviews.review(eq("ABC-1"), any()))
        .thenReturn(
            new Judgement("", Verdict.READY, List.of(unclear), "", List.of(), "", Press.NONE))
        .thenReturn(new Judgement("", Verdict.READY, List.of(lift), "", List.of(), "", Press.NONE));

    assertThat(panel.ask("ABC-1", stopped, config))
        .contains(new MasterStopAnswer(MasterStopAnswer.Kind.LIFT, "the work moved"));
  }

  @Test
  void leavesTheStopToTheHumanWhereTheSecondAnswerIsNoVerbEither() {
    when(briefs.master("ABC-1", config)).thenReturn(Optional.of("the brief"));
    Finding unclear = new Finding("", "lift", "", "", "", "");
    when(reviews.review(eq("ABC-1"), any()))
        .thenReturn(
            new Judgement("", Verdict.READY, List.of(unclear), "", List.of(), "", Press.NONE));

    assertThat(panel.ask("ABC-1", stopped, config)).isEmpty();
    verify(reviews, times(2)).review(eq("ABC-1"), any());
  }

  @Test
  void leavesTheStopToTheHumanWhereTheReviewFailed() {
    when(briefs.master("ABC-1", config)).thenReturn(Optional.of("the brief"));
    when(reviews.review(eq("ABC-1"), any())).thenReturn(Judgement.failed("no answer"));

    assertThat(panel.ask("ABC-1", stopped, config)).isEmpty();
  }

  @Test
  void asksNothingWhereTheTaskHoldsNoStop() {
    TaskState running = TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build();
    when(briefs.master("ABC-1", config)).thenReturn(Optional.of("the brief"));

    assertThat(panel.ask("ABC-1", running, config)).isEmpty();
    verifyNoInteractions(reviews);
  }
}
