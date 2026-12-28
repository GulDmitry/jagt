package dev.jagt.orchestrator.flow.session;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.task.turn.AgentReport;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SilenceTest {

  private static final Session GONE =
      Session.defaults().withHalt(new Session.Halt(Session.Halt.Kind.GONE, 4_000, "boom"));

  @Test
  void isSilentSinceTheEndWhereTheAgentIsExpectedToWork() {
    TaskState task =
        TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
            .work(wb -> wb.session(GONE))
            .build();

    assertThat(Silence.silentSince(task)).isEqualTo(4_000);
    assertThat(Silence.silentBecause(task)).isEqualTo("the session ended: boom");
  }

  @Test
  @Tag("scenario:session-host/a-long-command")
  void namesTheCommandAndItsAgeWhereItRanPastTheCeilingWithNoSign() {
    Session hung =
        Session.defaults()
            .withMovedAt(1)
            .withQuietSince(3_660_000)
            .withCommand(new Session.Command("sleep", 60_000))
            .withWindow(new Session.Window(Session.Window.State.RUNNING, 1, 0));
    TaskState task =
        TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
            .work(wb -> wb.session(hung))
            .build();

    assertThat(Silence.silentBecause(task)).isEqualTo("sleep has run 60 min with no sign of life");
  }

  @Test
  void isNotSilentWhereTheStatusIdlesByDesign() {
    TaskState task =
        TaskStateBuilder.of("api", "/wt", TaskStatus.REVIEW_PENDING)
            .work(wb -> wb.session(GONE))
            .build();

    assertThat(Silence.silent(task)).isFalse();
  }

  @Test
  void isNotSilentWhileTheSessionWaitsOnDependencyItNamed() {
    TaskState task =
        TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
            .standing(sb -> sb.report(AgentReport.WAIT))
            .work(wb -> wb.session(GONE))
            .build();

    assertThat(Silence.silent(task)).isFalse();
  }

  @ParameterizedTest
  @CsvSource({"0, 0", "2000, 3000"})
  void isWakeableNotSilentWhereTurnEndedWithOrWithoutItsOwnReportAndProcessRuns(
      long workStartedAt, long reportedAt) {
    TaskState task =
        TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
            .work(wb ->
                wb.session(
                    Session.defaults()
                        .withWorkStartedAt(workStartedAt)
                        .withReportedAt(reportedAt)
                        .withHalt(new Session.Halt(Session.Halt.Kind.IDLE, 4_000, null))
                        .withQuietSince(5_000)
                        .withWindow(new Session.Window(Session.Window.State.RUNNING, 1, 0))))
            .build();

    assertThat(Silence.silentSince(task)).isZero();
    assertThat(Silence.wakeableSince(task)).isEqualTo(5_000);
  }

  @Test
  void isSilentAtOnceWhereProcessDoesNotRun() {
    TaskState task =
        TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
            .work(wb ->
                wb.session(
                    Session.defaults()
                        .withHalt(new Session.Halt(Session.Halt.Kind.IDLE, 4_000, null))
                        .withQuietSince(5_000)
                        .withWindow(new Session.Window(Session.Window.State.DEAD_SHELL, 1, 0))))
            .build();

    assertThat(Silence.silentSince(task)).isEqualTo(5_000);
    assertThat(Silence.wakeableSince(task)).isZero();
  }

  @Test
  void hasNoWordsForQuietSessionThatNeverSaidAnything() {
    TaskState task =
        TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
            .work(wb -> wb.session(Session.defaults().withQuietSince(3_000)))
            .build();

    assertThat(Silence.silentSince(task)).isEqualTo(3_000);
    assertThat(Silence.silentBecause(task)).isNull();
  }

  @Test
  void namesFailedTurnWithItsCauseWhereOneWasGiven() {
    TaskState failed =
        TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
            .work(wb ->
                wb.session(
                    Session.defaults()
                        .withHalt(new Session.Halt(Session.Halt.Kind.FAILED, 4_000, "boom"))))
            .build();
    TaskState unexplained =
        TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
            .work(wb ->
                wb.session(
                    Session.defaults()
                        .withHalt(new Session.Halt(Session.Halt.Kind.FAILED, 4_000, null))))
            .build();

    assertThat(Silence.silentBecause(failed)).isEqualTo("its turn failed: boom");
    assertThat(Silence.silentBecause(unexplained)).isEqualTo("its turn failed");
  }

  @Test
  void namesAnEndedTurnAndWhetherItsProcessStillRuns() {
    Session.Halt idle = new Session.Halt(Session.Halt.Kind.IDLE, 4_000, null);
    TaskState stopped =
        TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
            .work(wb -> wb.session(Session.defaults().withHalt(idle).withQuietSince(5_000)))
            .build();

    assertThat(Silence.silentBecause(stopped))
        .isEqualTo("its turn ended and nothing has moved since");
  }

  @Test
  void namesTheRunningProcessOfSessionQuietWithoutAnySign() {
    TaskState task =
        TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
            .work(wb ->
                wb.session(
                    Session.defaults()
                        .withQuietSince(3_000)
                        .withWindow(new Session.Window(Session.Window.State.RUNNING, 1, 0))))
            .build();

    assertThat(Silence.silentBecause(task)).isEqualTo("no sign of life, process running");
  }
}
