package dev.jagt.orchestrator.flow.session;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.task.turn.AgentReport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SilenceUnaskedTest {

  @ParameterizedTest
  @CsvSource({"QUESTION, IDLE, 0", "PLAIN, IDLE, 5000", "QUESTION, GONE, 4000"})
  void waitsOnNoOneWhereTheTurnEndedAfterItsOwnQuestionAndOnlyThen(
      AgentReport report, Session.Halt.Kind kind, long since) {
    TaskState task =
        TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
            .standing(sb -> sb.report(report))
            .work(wb ->
                wb.session(
                    Session.defaults()
                        .withHalt(new Session.Halt(kind, 4_000, null))
                        .withQuietSince(5_000)
                        .withWindow(new Session.Window(Session.Window.State.DEAD_SHELL, 1, 0))))
            .build();

    assertThat(Silence.silentSinceUnasked(task)).isEqualTo(since);
  }

  @Test
  void waitsOnNoOneWhereQuietSessionThatSaidNothingFollowsItsOwnQuestion() {
    TaskState task =
        TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
            .standing(sb -> sb.report(AgentReport.QUESTION))
            .work(wb -> wb.session(Session.defaults().withQuietSince(3_000)))
            .build();

    assertThat(Silence.silentSinceUnasked(task)).isZero();
  }

  @Test
  void hasNoWordsForSessionThatIsNotSilent() {
    TaskState task =
        TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
            .work(wb -> wb.session(Session.defaults()))
            .build();

    assertThat(Silence.silentBecause(task)).isNull();
  }
}
