package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.StopTriage;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.ToldOnce;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class TaskReducerAppliedMovesTest {

  private final List<AppliedMove> applied = new ArrayList<>();
  private final TaskReducer reducer =
      new TaskReducer(
          new TaskChart(Composition.builtIn()), _ -> {}, _ -> {}, _ -> {}, applied::add);

  private final TaskState task =
      TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
          .ticket(tb -> tb.alias("ABC-42"))
          .build();

  @Test
  void reportsTheMoveWithTheTaskAliasAndTheTimeItWasAppliedWith() {
    TaskStop pause = new TaskStop(TaskStop.Trigger.PAUSE, 4_000, "you paused it");

    reducer.standing().stop(task, pause, 4_000);

    assertThat(applied)
        .containsExactly(new AppliedMove("ABC-42", new TaskMove.StopSet(pause), 4_000));
  }

  @Test
  void reportsWhatWasToldOnce() {
    TaskState told = reducer.gates().told(task, ToldOnce.Kind.REVIEW_WINDOW, "r1");

    assertThat(told.round().toldOrNone().said(ToldOnce.Kind.REVIEW_WINDOW, "r1")).isTrue();
    assertThat(applied)
        .containsExactly(
            new AppliedMove("ABC-42", new TaskMove.Told(ToldOnce.Kind.REVIEW_WINDOW, "r1"), 0));
  }

  @Test
  void reportsAnUntellingOfBothKindsNamed() {
    TaskState told = reducer.gates().told(task, ToldOnce.Kind.REVIEW_WINDOW, "r1");
    applied.clear();

    TaskState untold =
        reducer.gates().untold(told, ToldOnce.Kind.REVIEW_WINDOW, ToldOnce.Kind.REVIEW_UNREAD);

    assertThat(untold.round().toldOrNone().has(ToldOnce.Kind.REVIEW_WINDOW)).isFalse();
    assertThat(applied)
        .containsExactly(
            new AppliedMove(
                "ABC-42",
                new TaskMove.Untold(
                    List.of(ToldOnce.Kind.REVIEW_WINDOW, ToldOnce.Kind.REVIEW_UNREAD)),
                0));
  }

  @Test
  void reportsTheUnresolvedThreadsOfTheListedRead() {
    TaskState read = reducer.hosts().threadsRead(task, 3);

    assertThat(read.checks().unresolvedThreads()).isEqualTo(3);
    assertThat(applied).containsExactly(new AppliedMove("ABC-42", new TaskMove.ThreadsRead(3), 0));
  }

  @Test
  void reportsTheTriageOfTheStopWhoseKeyMatches() {
    TaskStop stop = new TaskStop(TaskStop.Trigger.PAUSE, 1_000, "you paused it");
    TaskState stopped = reducer.standing().stop(task, stop, 1_000);
    applied.clear();
    StopTriage read = StopTriage.failed("no log");

    TaskState triaged = reducer.standing().triaged(stopped, stop.key(), read);

    assertThat(triaged.work().stop()).extracting(TaskStop::triage).isEqualTo(read);
    assertThat(applied)
        .containsExactly(new AppliedMove("ABC-42", new TaskMove.StopTriaged(stop.key(), read), 0));
  }

  @Test
  void reportsMarkKeptOnStepAndItsRemoval() {
    TaskState marked = reducer.books().marked(task, "ship", "APPROVED");

    assertThat(marked.work().turnOrNone().mark("ship")).isEqualTo("APPROVED");
    assertThat(reducer.books().unmarked(marked, "ship").work().turnOrNone().mark("ship")).isNull();
    assertThat(applied)
        .containsExactly(
            new AppliedMove("ABC-42", new Bookkeeping.Marked("ship", "APPROVED"), 0),
            new AppliedMove("ABC-42", new Bookkeeping.Unmarked("ship"), 0));
  }

  @Test
  @Tag("scenario:board-workspace/a-task-is-shelved-and-taken-back")
  void setsAndClearsTheShelfFlagWithoutMovingTheStatus() {
    TaskState shelved = reducer.reduce(task, new Bookkeeping.ShelfSet(true), null, false, 0);

    TaskState back = reducer.reduce(shelved, new Bookkeeping.ShelfSet(false), null, false, 0);

    assertThat(task.ticket().shelved()).isFalse();
    assertThat(shelved.ticket().shelved()).isTrue();
    assertThat(shelved.standing().status()).isEqualTo(TaskStatus.IN_PROGRESS);
    assertThat(back.ticket().shelved()).isFalse();
    assertThat(applied)
        .containsExactly(
            new AppliedMove("ABC-42", new Bookkeeping.ShelfSet(true), 0),
            new AppliedMove("ABC-42", new Bookkeeping.ShelfSet(false), 0));
  }

  @Test
  @Tag("scenario:board-workspace/a-shelved-task-gets-news")
  void keepsTaskShelvedwhenStopIsSetOnIt() {
    TaskState shelved = reducer.reduce(task, new Bookkeeping.ShelfSet(true), null, false, 0);
    TaskStop pause = new TaskStop(TaskStop.Trigger.PAUSE, 4_000, "you paused it");

    TaskState stopped = reducer.standing().stop(shelved, pause, 4_000);

    assertThat(stopped.work().stopped()).isTrue();
    assertThat(stopped.ticket().shelved()).isTrue();
  }

  @Test
  void countsTheSpendOfLogOnceWhereItsMarkStillStandsAtTheStartOfTheRead() {
    TokenUsage usage = TokenUsage.ofCall(10, 0, 5, 0.25);
    TaskState counted = reducer.books().spend().spendCounted(task, "/log", 0, usage, 40);

    TaskState again = reducer.books().spend().spendCounted(counted, "/log", 0, usage, 40);

    assertThat(again.gate().agentSpendOrNone().markFor("/log")).isEqualTo(40);
    assertThat(again.gate().agentSpendOrNone().usageOrNone()).isEqualTo(usage);
  }

  @Test
  void reportsNothingWhereNoStopStandsToTriage() {
    reducer.standing().triaged(task, "any", StopTriage.failed("no log"));

    assertThat(applied).isEmpty();
  }
}
