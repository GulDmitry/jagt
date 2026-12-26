package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestSessionWorldBuilder.sessionWorld;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.port.agent.Rung;
import dev.jagt.orchestrator.port.terminal.WindowScreen;
import dev.jagt.orchestrator.service.relay.SessionRelay;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.session.Session;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RelayDeliveryTest {

  @TempDir private Path root;

  private StateService state;
  private AgentSessions sessions;
  private SessionRelay relay;
  private TaskState inProgress;
  private final SessionHostModel host = SessionHostModel.claude();

  @BeforeEach
  void wiresDeliveryOverAnEmptyState() throws Exception {
    state = stateService().withRoot(root).build();
    var wired = sessionWorld().withRoot(root).build(state, host);
    sessions = wired.sessions();
    relay = wired.relay();
    inProgress = TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS).build();
  }

  @Nested
  class WhenTheAgentIsNudged {

    @Test
    void nudgesAnAgentThatIsAlreadyRunningWhenNewInstructionsArrive() {
      state.putTask("ABC-1", inProgress);
      host.agentRunning("jagt", "ABC-1");
      when(host.input().nudgeTaskWindow(eq("jagt"), eq("ABC-1"), anyString())).thenReturn(true);

      assertThat(relay.writeTaskContext("ABC-1", "new instructions")).contains("nudged");
    }

    @Test
    void readsTheCacheLifetimeOnceWhenNudgingWarmSession() {
      state.putTask(
          "ABC-1",
          inProgress.withWork(w ->
              w.withSession(
                  Session.defaults()
                      .withHalt(new Session.Halt(Session.Halt.Kind.IDLE, 5_000, null)))));
      host.agentRunning("jagt", "ABC-1");
      when(host.input().nudgeTaskWindow(eq("jagt"), eq("ABC-1"), anyString())).thenReturn(true);
      when(host.roles().transcript().pastCacheLifetime(5_000L, java.time.Duration.ofHours(1)))
          .thenReturn(false, true);

      String answer = relay.writeTaskContext("ABC-1", "new instructions");

      assertThat(answer).contains("nudged");
      verify(host.roles().transcript(), times(1))
          .pastCacheLifetime(5_000L, java.time.Duration.ofHours(1));
    }

    @Test
    void pressesEnterAgainOnNudgeLeftUnsentAsTheSessionsTurnEnded() {
      state.putTask("ABC-1", inProgress);
      String left =
          """
          ────
          ❯ task_context.md changed — re-read it now and follow the
            new instructions.
          ────\
          """;
      host.agentRunning("jagt", "ABC-1");
      when(host.screen().screenOf("jagt", "ABC-1"))
          .thenReturn(Optional.of("❯ "))
          .thenReturn(Optional.of(left))
          .thenReturn(Optional.of("❯ "));
      when(host.roles().screen().draft(left))
          .thenReturn(Optional.of("task_context.md changed — re-read it now and follow the"));
      when(host.input()
              .nudgeTaskWindow(
                  "jagt",
                  "ABC-1",
                  "task_context.md changed — re-read it now and follow the new instructions."))
          .thenReturn(true);
      when(host.input().submitTaskWindow("jagt", "ABC-1")).thenReturn(true);

      String answer = relay.writeTaskContext("ABC-1", "probes failed");

      assertThat(answer).contains("nudged");
      verify(host.input()).submitTaskWindow("jagt", "ABC-1");
    }

    @Test
    void namesTheNudgeFailedWhenItNeverLeavesTheInput() {
      state.putTask("ABC-1", inProgress);
      String left = "❯ task_context.md changed — re-read it now and follow the new instructions.";
      host.agentRunning("jagt", "ABC-1");
      when(host.screen().screenOf("jagt", "ABC-1"))
          .thenReturn(Optional.of("❯ "))
          .thenReturn(Optional.of(left));
      when(host.roles().screen().draft(left))
          .thenReturn(
              Optional.of(
                  "task_context.md changed — re-read it now and follow the new instructions."));
      when(host.input().nudgeTaskWindow(eq("jagt"), eq("ABC-1"), anyString())).thenReturn(true);
      when(host.input().submitTaskWindow("jagt", "ABC-1")).thenReturn(true);

      String answer = relay.writeTaskContext("ABC-1", "probes failed");

      assertThat(answer).contains("the nudge failed", "unsent");
      verify(host.input(), times(3)).submitTaskWindow("jagt", "ABC-1");
    }

    @Test
    void saysTheNudgeWasDeliveredWhenOnlyTheLastEnterSentIt() {
      state.putTask("ABC-1", inProgress);
      String left = "❯ " + AgentWindows.NUDGE;
      host.agentRunning("jagt", "ABC-1");
      when(host.screen().screenOf("jagt", "ABC-1"))
          .thenReturn(Optional.of("❯ "))
          .thenReturn(Optional.of(left))
          .thenReturn(Optional.of(left))
          .thenReturn(Optional.of(left))
          .thenReturn(Optional.of("❯ "));
      when(host.roles().screen().draft(left)).thenReturn(Optional.of(AgentWindows.NUDGE));
      when(host.input().nudgeTaskWindow("jagt", "ABC-1", AgentWindows.NUDGE)).thenReturn(true);
      when(host.input().submitTaskWindow("jagt", "ABC-1")).thenReturn(true);

      String answer = relay.writeTaskContext("ABC-1", "probes failed");

      assertThat(answer).contains("nudged");
      verify(host.input(), times(3)).submitTaskWindow("jagt", "ABC-1");
    }

    @Test
    void nudgesTheRunningConversationWhenItIsStillWithinItsCacheLifetime() {
      state.putTask(
          "ABC-1", TaskStateBuilder.of("proj", root.toString(), TaskStatus.REVIEW_PENDING).build());
      host.agentRunning("jagt", "ABC-1");
      when(host.input().nudgeTaskWindow(eq("jagt"), eq("ABC-1"), anyString())).thenReturn(true);

      relay.writeTaskContext("ABC-1", "Review round for http://mr/1.");

      verify(host.tasks(), never())
          .openTaskWindow(
              anyString(), anyString(), anyString(), any(), any(), eq(LaunchMode.WORK), any());
    }

    @ParameterizedTest
    @CsvSource({"150001, 1, fresh session was started", "149999, 0, nudged"})
    void startsFreshSessionForInstructionsOnlyWhereTheLastCallPassedTheContextLimit(
        long context, int fresh, String told) {
      state.putTask(
          "ABC-1", TaskStateBuilder.of("proj", root.toString(), TaskStatus.REVIEW_PENDING).build());
      host.agentRunning("jagt", "ABC-1");
      when(host.roles().transcript().lastContextTokens(root))
          .thenReturn(new Reading.Read<>(context));
      when(host.input().nudgeTaskWindow(eq("jagt"), eq("ABC-1"), anyString())).thenReturn(true);

      String answer = relay.writeTaskContext("ABC-1", "Review round for http://mr/1.");

      assertThat(answer).contains(told);
      verify(host.tasks(), after(300).times(fresh))
          .openTaskWindow(
              anyString(), anyString(), eq("ABC-1"), any(), any(), eq(LaunchMode.WORK), any());
    }

    @Test
    void reEntersTheSessionOfTaskWhoseWindowIsGoneRatherThanDroppingTheRelay() {
      state.putTask("ABC-1", inProgress);
      when(host.screen().taskWindowState("jagt", "ABC-1"))
          .thenReturn(WindowScreen.WindowState.MISSING);

      assertThat(relay.writeTaskContext("ABC-1", "new instructions")).contains("re-entered");
      verify(host.tasks()).reviveTaskWindow(anyString(), anyString(), eq("ABC-1"), any(), any());
    }

    @Test
    void nudgesTheSessionHumanJustRestartedRatherThanStartingItFreshAgain() {
      state.putTask(
          "ABC-1",
          inProgress.withWork(w ->
              w.withSession(
                  Session.defaults()
                      .withHalt(new Session.Halt(Session.Halt.Kind.IDLE, 5_000, null)))));
      when(host.runtime().displayName()).thenReturn("Claude");
      when(host.roles().transcript().pastCacheLifetime(5_000L, java.time.Duration.ofHours(1)))
          .thenReturn(true);
      sessions.openTaskTab("ABC-1", "auto");
      host.agentRunning("jagt", "ABC-1");
      when(host.input().nudgeTaskWindow(eq("jagt"), eq("ABC-1"), anyString())).thenReturn(true);

      relay.writeTaskContext("ABC-1", "new instructions");

      verify(host.input()).nudgeTaskWindow(eq("jagt"), eq("ABC-1"), anyString());
      verify(host.tasks(), times(1))
          .openTaskWindow(anyString(), anyString(), eq("ABC-1"), any(), any(), any(), any());
    }
  }

  @Nested
  class WhenHandedBackWorkIsRelayed {

    @Test
    void nudgesTheStillCachedRunningSession() {
      state.putTask(
          "ABC-1", TaskStateBuilder.of("proj", root.toString(), TaskStatus.REVIEW_PENDING).build());
      host.agentRunning("jagt", "ABC-1");
      when(host.input().nudgeTaskWindow(eq("jagt"), eq("ABC-1"), anyString())).thenReturn(true);

      assertThat(relay.relayFresh("ABC-1", "Review round for http://mr/1.")).contains("nudged");

      verify(host.tasks(), never())
          .openTaskWindow(
              anyString(), anyString(), anyString(), any(), any(), eq(LaunchMode.WORK), any());
    }

    @Test
    void startsFreshSessionWhenTheSessionIsGone() {
      state.putTask(
          "ABC-1", TaskStateBuilder.of("proj", root.toString(), TaskStatus.REVIEW_PENDING).build());
      when(host.screen().taskWindowState("jagt", "ABC-1"))
          .thenReturn(WindowScreen.WindowState.MISSING);

      assertThat(relay.relayFresh("ABC-1", "Review round for http://mr/1."))
          .contains("fresh session was started");
      verify(host.tasks())
          .openTaskWindow("jagt", "jagt", "ABC-1", null, root, LaunchMode.WORK, Rung.none());
      verify(host.input(), never()).nudgeTaskWindow(anyString(), anyString(), anyString());
    }

    @Test
    void startsFreshSessionOnceTheConversationIdledPastItsCacheLifetime() {
      state.putTask(
          "ABC-1",
          TaskStateBuilder.of("proj", root.toString(), TaskStatus.REVIEW_PENDING)
              .build()
              .withWork(w -> w.withSession(Session.defaults().withMovedAt(5_000))));
      host.agentRunning("jagt", "ABC-1");
      when(host.roles().transcript().pastCacheLifetime(5_000L, java.time.Duration.ofHours(1)))
          .thenReturn(true);
      when(host.input().nudgeTaskWindow(eq("jagt"), eq("ABC-1"), anyString())).thenReturn(true);

      assertThat(relay.relayFresh("ABC-1", "Review round for http://mr/1."))
          .contains("fresh session was started");
      verify(host.tasks())
          .openTaskWindow("jagt", "jagt", "ABC-1", null, root, LaunchMode.WORK, Rung.none());
    }
  }

  @Nested
  class WhenTheHumanIsTyping {

    @Test
    void typesNoNudgeIntoDraftTheHumanIsComposing() {
      state.putTask("ABC-1", inProgress);
      host.agentRunning("jagt", "ABC-1");
      when(host.screen().screenOf("jagt", "ABC-1"))
          .thenReturn(Optional.of("> where is the merge re"));
      when(host.roles().screen().holdsDraft("> where is the merge re")).thenReturn(true);

      String answer = relay.writeTaskContext("ABC-1", "new instructions");

      assertThat(answer).contains("the human is typing in the agent's window");
      verify(host.input(), after(1500).never())
          .nudgeTaskWindow(anyString(), anyString(), anyString());
    }

    @Test
    void sendsItsOwnUnsentNudgeInsteadOfWaitingForIt() {
      state.putTask("ABC-1", inProgress);
      host.agentRunning("jagt", "ABC-1");
      when(host.screen().screenOf("jagt", "ABC-1")).thenReturn(Optional.of("> nudge"));
      when(host.roles().screen().holdsDraft("> nudge")).thenReturn(true);
      when(host.roles().screen().draft("> nudge")).thenReturn(Optional.of(AgentWindows.NUDGE));
      when(host.input().submitTaskWindow("jagt", "ABC-1")).thenReturn(true);

      String answer = relay.writeTaskContext("ABC-1", "new instructions");

      assertThat(answer).doesNotContain("the human is typing");
      verify(host.input()).submitTaskWindow("jagt", "ABC-1");
    }

    @Test
    void nudgesOnceTheHumanHasSentTheirDraft() {
      state.putTask("ABC-1", inProgress);
      host.agentRunning("jagt", "ABC-1");
      when(host.screen().screenOf("jagt", "ABC-1"))
          .thenReturn(Optional.of("> where is the merge re"))
          .thenReturn(Optional.of("> "));
      when(host.roles().screen().holdsDraft("> where is the merge re")).thenReturn(true);

      relay.writeTaskContext("ABC-1", "new instructions");

      verify(host.input(), timeout(5000)).nudgeTaskWindow("jagt", "ABC-1", AgentWindows.NUDGE);
    }

    @Test
    void nudgesAtOnceWhereTheScreenCannotBeReadSinceNoDraftIsKnown() {
      state.putTask("ABC-1", inProgress);
      host.agentRunning("jagt", "ABC-1");
      when(host.screen().screenOf("jagt", "ABC-1"))
          .thenThrow(new IllegalStateException("capture-pane failed"));
      when(host.input().nudgeTaskWindow("jagt", "ABC-1", AgentWindows.NUDGE)).thenReturn(true);

      String answer = relay.writeTaskContext("ABC-1", "new instructions");

      assertThat(answer).contains("the agent was nudged");
    }

    @Test
    void nudgesNothingOnceTheWindowIsGoneWhileTheHumanWasTyping() {
      state.putTask("ABC-1", inProgress);
      when(host.screen().taskWindowState("jagt", "ABC-1"))
          .thenReturn(
              WindowScreen.WindowState.AGENT_RUNNING,
              WindowScreen.WindowState.AGENT_RUNNING,
              WindowScreen.WindowState.MISSING);
      when(host.screen().screenOf("jagt", "ABC-1"))
          .thenReturn(Optional.of("> where is the merge re"))
          .thenReturn(Optional.of("> "));
      when(host.roles().screen().holdsDraft("> where is the merge re")).thenReturn(true);

      relay.writeTaskContext("ABC-1", "new instructions");

      verify(host.input(), after(2500).never())
          .nudgeTaskWindow(anyString(), anyString(), anyString());
    }

    @Test
    void pressesEnterAgainOnTheNudgeTypedOnceTheHumanSentTheirDraftAndItStayedUnsent() {
      state.putTask("ABC-1", inProgress);
      String draft = "> where is the merge re";
      String left = "❯ " + AgentWindows.NUDGE;
      host.agentRunning("jagt", "ABC-1");
      when(host.screen().screenOf("jagt", "ABC-1"))
          .thenReturn(Optional.of(draft))
          .thenReturn(Optional.of("> "))
          .thenReturn(Optional.of(left))
          .thenReturn(Optional.of("> "));
      when(host.roles().screen().holdsDraft(draft)).thenReturn(true);
      when(host.roles().screen().draft(left)).thenReturn(Optional.of(AgentWindows.NUDGE));
      when(host.input().nudgeTaskWindow("jagt", "ABC-1", AgentWindows.NUDGE)).thenReturn(true);
      when(host.input().submitTaskWindow("jagt", "ABC-1")).thenReturn(true);

      relay.writeTaskContext("ABC-1", "new instructions");

      verify(host.input(), timeout(5000)).submitTaskWindow("jagt", "ABC-1");
    }
  }
}
