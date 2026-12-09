package dev.jagt.orchestrator.surface.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.Generation;
import dev.jagt.orchestrator.flow.session.SessionSign;
import dev.jagt.orchestrator.port.agent.AgentRuntime;
import dev.jagt.orchestrator.service.presence.SessionProbe;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.Set;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class SessionReportsTest {

  private final SessionSigns signs = mock(SessionSigns.class);
  private final AgentRuntime runtime = mock(AgentRuntime.class);
  private final TurnEnds turnEnds = mock(TurnEnds.class);
  private final Generation start = new Generation(Generation.Kind.SESSION_START, "3");

  @Nested
  class AskSignals {
    @Test
    void signsAnAskNamingTheToolWhenThePermissionPromptOpens() {
      new SessionReports(signs, runtime, turnEnds)
          .permissionAsked(
              "ABC-1",
              SessionReports.Report.defaults().withSessionStart(start).withToolName("Bash"));

      verify(signs).record("ABC-1", start, null, new SessionSign.TurnEnded(null));
      verify(signs)
          .asked(
              "ABC-1",
              start,
              new SessionSign.Asked("permission to use Bash", SessionSign.Asked.Channel.HOOK));
    }

    @Test
    void signsAnAskWithoutToolWhenThePermissionPromptNamesNone() {
      new SessionReports(signs, runtime, turnEnds)
          .permissionAsked("ABC-1", SessionReports.Report.defaults().withSessionStart(start));

      verify(signs)
          .asked(
              "ABC-1", start, new SessionSign.Asked("permission", SessionSign.Asked.Channel.HOOK));
    }

    @Test
    void signsNoAskForNotificationWhoseWordingSaysItNeedsPermission() {
      new SessionReports(signs, runtime, turnEnds)
          .record(
              "ABC-1",
              SessionProbe.State.IDLE,
              SessionReports.Report.defaults()
                  .withSessionStart(start)
                  .withSaid("Claude needs your permission to use Bash"));

      verify(signs).record("ABC-1", start, null, new SessionSign.TurnEnded(null));
      verify(signs, never()).asked(any(), any(), any());
    }
  }

  @Nested
  class SessionStateRecords {
    @Test
    void recordsSessionClearedOrResumedAsIdleBecauseNewStartFollows() {
      when(runtime.continuingEnds()).thenReturn(Set.of("clear", "resume"));

      new SessionReports(signs, runtime, turnEnds)
          .record(
              "ABC-1",
              SessionProbe.State.GONE,
              SessionReports.Report.defaults().withSessionStart(start).withEndedBy("clear"));

      verify(signs).record("ABC-1", start, null, new SessionSign.Restarted("clear"));
    }

    @Test
    void recordsSessionThatEndedForGoodAsGone() {
      when(runtime.continuingEnds()).thenReturn(Set.of("clear", "resume"));

      new SessionReports(signs, runtime, turnEnds)
          .record(
              "ABC-1",
              SessionProbe.State.GONE,
              SessionReports.Report.defaults()
                  .withSessionStart(start)
                  .withEndedBy("prompt_input_exit"));

      verify(signs).record("ABC-1", start, null, new SessionSign.Ended("prompt_input_exit"));
    }

    @Test
    void recordsUsageLimitFailureAsFailedAndSaysItIsOne() {
      when(runtime.rateLimitError()).thenReturn("rate_limit");

      boolean limit =
          new SessionReports(signs, runtime, turnEnds)
              .turnFailed(
                  "ABC-1",
                  SessionReports.Report.defaults()
                      .withSessionStart(start)
                      .withFailedOn("rate_limit"));

      verify(signs).record("ABC-1", start, null, new SessionSign.TurnFailed("rate_limit"));
      assertThat(limit).isTrue();
    }

    @Test
    void recordsAnyOtherFailureAsFailedNamingItAndSaysItIsNoLimit() {
      when(runtime.rateLimitError()).thenReturn("rate_limit");

      boolean limit =
          new SessionReports(signs, runtime, turnEnds)
              .turnFailed(
                  "ABC-1",
                  SessionReports.Report.defaults()
                      .withSessionStart(start)
                      .withFailedOn("overloaded"));

      verify(signs).record("ABC-1", start, null, new SessionSign.TurnFailed("overloaded"));
      assertThat(limit).isFalse();
    }

    @Test
    void recordsTurnEndAsTheSessionGoingIdleAndAnswersWithTheTurnsVerdict() {
      TaskState task =
          TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
              .ticket(tb -> tb.alias("a1"))
              .build();
      when(turnEnds.answer("ABC-1", task, false, false, null))
          .thenReturn("{\"decision\": \"block\"}");

      String answered =
          new SessionReports(signs, runtime, turnEnds)
              .turnEnded(
                  "ABC-1",
                  SessionReports.Report.defaults().withSessionStart(start).withTask(task),
                  false,
                  false);

      verify(signs).record("ABC-1", start, null, new SessionSign.TurnEnded(null));
      assertThat(answered).isEqualTo("{\"decision\": \"block\"}");
    }

    @Test
    void reportsSessionWaitingOnItsOwnBackgroundWorkAsWorkingSoItIsNeverCold() {
      TaskState task = TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build();

      new SessionReports(signs, runtime, turnEnds)
          .turnEnded(
              "ABC-1",
              SessionReports.Report.defaults().withSessionStart(start).withTask(task),
              false,
              true);

      verify(signs).record("ABC-1", start, null, new SessionSign.WorkStarted());
    }
  }

  @Nested
  class CompactionBriefs {
    @Test
    void handsCompactedSessionItsBriefBack() {
      when(runtime.compactedStart()).thenReturn("compact");

      String answered =
          new SessionReports(signs, runtime, turnEnds)
              .record(
                  "ABC-1",
                  SessionProbe.State.WORKING,
                  SessionReports.Report.defaults()
                      .withSessionStart(start)
                      .withStartedBy("compact"));

      assertThat(answered).contains("sub-agent for ABC-1", "task_request.md", "task_context.md");
    }

    @Test
    void restatesTheTaskAndItsOpenQuestionToCompactedSession() {
      when(runtime.compactedStart()).thenReturn("compact");
      TaskState task =
          TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
              .standing(sb -> sb.message("keep v2?").report(AgentReport.QUESTION))
              .ticket(tb ->
                  tb.alias("a1")
                      .title("Add v3 beside v2")
                      .ticketUrl("https://tracker.example/ABC-1"))
              .build();

      String answered =
          new SessionReports(signs, runtime, turnEnds)
              .record(
                  "ABC-1",
                  SessionProbe.State.WORKING,
                  SessionReports.Report.defaults()
                      .withSessionStart(start)
                      .withStartedBy("compact")
                      .withTask(task));

      assertThat(answered)
          .contains(
              "Add v3 beside v2",
              "https://tracker.example/ABC-1",
              "IN_PROGRESS",
              "your open question: keep v2?");
    }

    @Test
    void restatesTheLastReportAndTheBranchToCompactedSession() {
      when(runtime.compactedStart()).thenReturn("compact");
      TaskState task =
          TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
              .standing(sb -> sb.message("outcome=progress — v3 routes done"))
              .ticket(tb -> tb.alias("a1"))
              .build();

      String answered =
          new SessionReports(signs, runtime, turnEnds)
              .record(
                  "ABC-1",
                  SessionProbe.State.WORKING,
                  SessionReports.Report.defaults()
                      .withSessionStart(start)
                      .withStartedBy("compact")
                      .withTask(task));

      assertThat(answered)
          .contains("its branch, ABC-1", "your last report: outcome=progress — v3 routes done");
    }

    @Test
    void restatesNoReportToCompactedSessionTheTaskNeverHeardFrom() {
      when(runtime.compactedStart()).thenReturn("compact");
      TaskState task =
          TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
              .ticket(tb -> tb.alias("a1"))
              .build();

      String answered =
          new SessionReports(signs, runtime, turnEnds)
              .record(
                  "ABC-1",
                  SessionProbe.State.WORKING,
                  SessionReports.Report.defaults()
                      .withSessionStart(start)
                      .withStartedBy("compact")
                      .withTask(task));

      assertThat(answered).doesNotContain("your last report", "null");
    }
  }

  @Nested
  class StartAnswers {
    @Test
    void answersAnOrdinaryStartWithNothingAtAll() {
      when(runtime.compactedStart()).thenReturn("compact");

      String answered =
          new SessionReports(signs, runtime, turnEnds)
              .record(
                  "ABC-1",
                  SessionProbe.State.WORKING,
                  SessionReports.Report.defaults()
                      .withSessionStart(start)
                      .withStartedBy("startup"));

      assertThat(answered).isEmpty();
    }

    @Test
    void briefsNothingWhenTheCliSaysNothingAboutWhySessionStarted() {
      when(runtime.compactedStart()).thenReturn("");

      String answered =
          new SessionReports(signs, runtime, turnEnds)
              .record(
                  "ABC-1",
                  SessionProbe.State.WORKING,
                  SessionReports.Report.defaults()
                      .withSessionStart(start)
                      .withStartedBy("compact"));

      assertThat(answered).isEmpty();
    }
  }
}
