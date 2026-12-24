package dev.jagt.orchestrator.job.idlesession;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.SessionActivity;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.task.turn.AgentReport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class IdleSessionsTest {

  private final SessionActivity activity = mock(SessionActivity.class);
  private final ConfigService configService = mock(ConfigService.class);
  private final IdleSessions idle = new IdleSessions(activity, configService);

  @BeforeEach
  void configDefaults() {
    when(configService.load()).thenReturn(ConfigFile.defaults());
  }

  @Test
  void endsColdSessionAwaitingReview() {
    when(activity.cold("ABC-42")).thenReturn(true);

    assertThat(
            idle.endable(
                "ABC-42",
                TaskStateBuilder.of("api", "/wt", TaskStatus.REVIEW_PENDING)
                    .standing(sb -> sb.report(AgentReport.PLAIN))
                    .work(wb -> wb.session(Session.defaults().withMovedAt(7_000)))
                    .build()))
        .isTrue();
  }

  @Test
  void endsColdSessionWaitingOnDependency() {
    when(activity.cold("ABC-42")).thenReturn(true);

    assertThat(
            idle.endable(
                "ABC-42",
                TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
                    .standing(sb -> sb.report(AgentReport.WAIT))
                    .work(wb -> wb.session(Session.defaults().withMovedAt(7_000)))
                    .build()))
        .isTrue();
  }

  @Test
  void keepsColdSessionInProgressWithoutWaitReport() {
    when(activity.cold("ABC-42")).thenReturn(true);

    assertThat(
            idle.endable(
                "ABC-42",
                TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
                    .standing(sb -> sb.report(AgentReport.PLAIN))
                    .work(wb -> wb.session(Session.defaults().withMovedAt(7_000)))
                    .build()))
        .isFalse();
  }

  @Test
  void keepsSessionWithinTheCacheLifetime() {
    when(activity.cold("ABC-42")).thenReturn(false);

    assertThat(
            idle.endable(
                "ABC-42",
                TaskStateBuilder.of("api", "/wt", TaskStatus.REVIEW_PENDING)
                    .standing(sb -> sb.report(AgentReport.PLAIN))
                    .work(wb -> wb.session(Session.defaults().withMovedAt(7_000)))
                    .build()))
        .isFalse();
  }

  @Test
  void keepsSessionWhoseQuestionIsOpen() {
    when(activity.cold("ABC-42")).thenReturn(true);

    assertThat(
            idle.endable(
                "ABC-42",
                TaskStateBuilder.of("api", "/wt", TaskStatus.REVIEW_PENDING)
                    .standing(sb -> sb.report(AgentReport.QUESTION))
                    .work(wb -> wb.session(Session.defaults().withMovedAt(7_000)))
                    .build()))
        .isFalse();
  }

  @Test
  void keepsSessionWhoseWindowHoldsDraft() {
    when(activity.cold("ABC-42")).thenReturn(true);
    when(activity.composing("ABC-42")).thenReturn(true);

    assertThat(
            idle.endable(
                "ABC-42",
                TaskStateBuilder.of("api", "/wt", TaskStatus.REVIEW_PENDING)
                    .standing(sb -> sb.report(AgentReport.PLAIN))
                    .work(wb -> wb.session(Session.defaults().withMovedAt(7_000)))
                    .build()))
        .isFalse();
  }

  @Test
  void keepsTaskWhoseSessionNeverStarted() {
    when(activity.cold("ABC-42")).thenReturn(true);
    TaskState fresh = TaskStateBuilder.of("api", "/wt", TaskStatus.REVIEW_PENDING).build();

    assertThat(idle.endable("ABC-42", fresh)).isFalse();
  }
}
