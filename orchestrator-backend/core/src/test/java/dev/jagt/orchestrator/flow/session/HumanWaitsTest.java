package dev.jagt.orchestrator.flow.session;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.FinishedTask;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.HumanWait;
import dev.jagt.orchestrator.task.turn.HumanWait.Why;
import dev.jagt.orchestrator.task.turn.Turn.Holder;
import java.util.List;
import org.junit.jupiter.api.Test;

class HumanWaitsTest {

  @Test
  void opensAnIntervalWhenTheTurnPassesToTheHumanAndClosesItWhenItLeaves() {
    TaskState asking =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .standing(sb -> sb.report(AgentReport.QUESTION))
            .build();

    TaskState opened = HumanWaits.noted(asking, Holder.Fixed.HUMAN, false, 100);
    TaskState closed =
        HumanWaits.noted(
            opened.withStanding(s -> s.withReport(AgentReport.PLAIN)),
            Holder.Fixed.SESSION,
            false,
            250);

    assertThat(opened.work().waits()).containsExactly(new HumanWait(100, 0, Why.QUESTION));
    assertThat(closed.work().waits()).containsExactly(new HumanWait(100, 250, Why.QUESTION));
  }

  @Test
  void namesTheIntervalOpenedWhenTheTurnPassesToTheHuman() {
    TaskState asking =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .standing(sb -> sb.report(AgentReport.QUESTION))
            .build();

    TaskState noted = HumanWaits.noted(asking, Holder.Fixed.HUMAN, false, 100);

    assertThat(HumanWaits.opened(asking, noted)).contains(new HumanWait(100, 0, Why.QUESTION));
  }

  @Test
  void namesNoOpenedIntervalWhileTheSameWaitStillStands() {
    TaskState waiting =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .work(wb -> wb.waits(List.of(new HumanWait(100, 0, Why.QUESTION))))
            .build();

    assertThat(HumanWaits.opened(waiting, waiting)).isEmpty();
  }

  @Test
  void keepsTheOpenIntervalWhileTheHumanStillHoldsTheTurnForTheSameReason() {
    TaskState asking =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .standing(sb -> sb.report(AgentReport.QUESTION))
            .work(wb -> wb.waits(List.of(new HumanWait(100, 0, Why.QUESTION))))
            .build();

    TaskState noted = HumanWaits.noted(asking, Holder.Fixed.HUMAN, false, 900);

    assertThat(noted).isSameAs(asking);
  }

  @Test
  void splitsTheIntervalWhereStopTakesOverTheReasonForWaiting() {
    TaskState stopped =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_FAILED)
            .work(wb ->
                wb.stop(new TaskStop(TaskStop.Trigger.MISS, 300, "no case"))
                    .waits(List.of(new HumanWait(100, 0, Why.STATUS))))
            .build();

    TaskState noted = HumanWaits.noted(stopped, Holder.Fixed.HUMAN, false, 300);

    assertThat(noted.work().waits())
        .containsExactly(new HumanWait(100, 300, Why.STATUS), new HumanWait(300, 0, Why.STOP));
  }

  @Test
  void namesPermissionPromptApartFromQuestion() {
    TaskState prompt =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .standing(sb -> sb.report(AgentReport.PERMISSION))
            .build();

    TaskState noted = HumanWaits.noted(prompt, Holder.Fixed.HUMAN, false, 5);

    assertThat(noted.work().waits()).containsExactly(new HumanWait(5, 0, Why.PERMISSION));
  }

  @Test
  void opensNothingWhileAnotherHoldsTheTurn() {
    TaskState working = TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build();

    TaskState noted = HumanWaits.noted(working, Holder.Fixed.ARBITER, false, 5);

    assertThat(noted).isSameAs(working);
  }

  @Test
  void keepsTheNewestFiftyIntervalsOnly() {
    List<HumanWait> fifty =
        java.util.stream.IntStream.rangeClosed(1, HumanWaits.MAX)
            .mapToObj(i -> new HumanWait(i, i + 1, Why.STATUS))
            .toList();
    TaskState full =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_FAILED)
            .work(wb -> wb.waits(fifty))
            .build();

    TaskState noted = HumanWaits.noted(full, Holder.Fixed.HUMAN, false, 999);

    assertThat(noted.work().waits())
        .hasSize(HumanWaits.MAX)
        .doesNotContain(new HumanWait(1, 2, Why.STATUS))
        .contains(new HumanWait(999, 0, Why.STATUS));
  }

  @Test
  void endsAnIntervalStillOpenWhenTheTaskIsRetiredIntoItsFinishedRecord() {
    TaskState retired =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.DONE)
            .work(wb -> wb.waits(List.of(new HumanWait(100, 0, Why.STATUS))))
            .build();

    FinishedTask finished = FinishedTask.of("ABC-42", retired, 700);

    assertThat(finished.course().waits()).containsExactly(new HumanWait(100, 700, Why.STATUS));
  }

  @Test
  void namesVerdictTheMasterLeftToTheHumanApartFromStatusThatIsTheHumans() {
    TaskState round = TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING).build();

    TaskState judged = HumanWaits.noted(round, Holder.Fixed.HUMAN, true, 5);

    assertThat(judged.work().waits()).containsExactly(new HumanWait(5, 0, Why.VERDICT));
  }
}
