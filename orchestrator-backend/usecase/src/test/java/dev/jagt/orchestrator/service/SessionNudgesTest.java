package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestSessionWorldBuilder.sessionWorld;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.port.agent.Rung;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Observation;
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

class SessionNudgesTest {

  @TempDir private Path root;

  private StateService state;
  private SessionNudges nudges;
  private TaskState inProgress;
  private final SessionHostModel host = SessionHostModel.claude();

  @BeforeEach
  void wiresNudgesOverAnEmptyState() throws Exception {
    state = stateService().withRoot(root).build();
    var wired = sessionWorld().withRoot(root).build(state, host);
    nudges = wired.nudges();
    inProgress = TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS).build();
  }

  @Nested
  class WhenTheNudgeIsLeftUnsent {

    @Test
    void pressesEnterOnTheNudgeLeftUnsentInAnIdleSessionsInput() {
      state.putTask("ABC-1", inProgress);
      String idle = "❯ task_context.md changed — re-read it now and follow the new instructions.";
      when(host.screen().screenOf("jagt", "ABC-1")).thenReturn(new Reading.Read<>(idle));
      when(host.roles().screen().draft(idle))
          .thenReturn(
              Optional.of(
                  "task_context.md changed — re-read it now and follow the new instructions."));
      when(host.input().submitTaskWindow("jagt", "ABC-1")).thenReturn(true);

      assertThat(nudges.resubmitUnsentNudge("ABC-1")).isTrue();
      verify(host.input()).submitTaskWindow("jagt", "ABC-1");
    }

    @Test
    void pressesNothingOnTheHumansOwnDraft() {
      state.putTask("ABC-1", inProgress);
      when(host.screen().screenOf("jagt", "ABC-1")).thenReturn(new Reading.Read<>("screen"));
      when(host.roles().screen().draft("screen"))
          .thenReturn(Optional.of("where is the merge request for the nudge"));

      assertThat(nudges.resubmitUnsentNudge("ABC-1")).isFalse();
      verify(host.input(), never()).submitTaskWindow(anyString(), anyString());
    }

    @Test
    void pressesNothingWhileSessionsTurnIsRunning() {
      state.putTask("ABC-1", inProgress);
      when(host.screen().screenOf("jagt", "ABC-1")).thenReturn(new Reading.Read<>("screen"));
      when(host.roles().screen().working("screen")).thenReturn(true);
      when(host.roles().screen().draft("screen"))
          .thenReturn(
              Optional.of(
                  "task_context.md changed — re-read it now and follow the new instructions."));

      assertThat(nudges.resubmitUnsentNudge("ABC-1")).isFalse();
      verify(host.input(), never()).submitTaskWindow(anyString(), anyString());
    }

    @ParameterizedTest
    @CsvSource({
      "task_context.md changed — re-read it,true",
      "task_context.md changed — re-read i,false"
    })
    void takesAnInputAsTheNudgeOnlyWhenItIsAtLeastHalfOfIt(String draft, boolean pressed) {
      state.putTask("ABC-1", inProgress);
      when(host.screen().screenOf("jagt", "ABC-1")).thenReturn(new Reading.Read<>("screen"));
      when(host.roles().screen().draft("screen")).thenReturn(Optional.of(draft));
      when(host.input().submitTaskWindow("jagt", "ABC-1")).thenReturn(true);

      assertThat(nudges.resubmitUnsentNudge("ABC-1")).isEqualTo(pressed);
    }

    @Test
    void pressesNothingMoreWhereTheWindowRefusedTheEnter() {
      state.putTask("ABC-1", inProgress);
      when(host.screen().screenOf("jagt", "ABC-1")).thenReturn(new Reading.Read<>("screen"));
      when(host.roles().screen().draft("screen"))
          .thenReturn(
              Optional.of(
                  "task_context.md changed — re-read it now and follow the new instructions."));
      when(host.input().submitTaskWindow("jagt", "ABC-1")).thenReturn(false);

      assertThat(nudges.resubmitUnsentNudge("ABC-1")).isFalse();
    }

    @Test
    void pressesNothingWhereTheScreenCannotBeRead() {
      state.putTask("ABC-1", inProgress);
      when(host.screen().screenOf("jagt", "ABC-1"))
          .thenReturn(new Reading.Unreadable<>(Observation.Cause.FAILED));

      assertThat(nudges.resubmitUnsentNudge("ABC-1")).isFalse();
      verify(host.input(), never()).submitTaskWindow(anyString(), anyString());
    }
  }

  @Nested
  class WhenTheSessionIsCold {

    @Test
    void startsFreshSessionInsteadOfPressingEnterOnTheNudgeOfSessionColdPastItsCacheLifetime() {
      state.putTask(
          "ABC-1",
          TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS)
              .build()
              .withWork(w -> w.withSession(Session.defaults().withMovedAt(5_000))));
      String idle = "❯ task_context.md changed — re-read it now and follow the new instructions.";
      when(host.screen().screenOf("jagt", "ABC-1")).thenReturn(new Reading.Read<>(idle));
      when(host.roles().screen().draft(idle))
          .thenReturn(
              Optional.of(
                  "task_context.md changed — re-read it now and follow the new instructions."));
      when(host.roles().transcript().pastCacheLifetime(5_000L, java.time.Duration.ofHours(1)))
          .thenReturn(true);

      boolean pressed = nudges.resubmitUnsentNudge("ABC-1");

      assertThat(pressed).isFalse();
      verify(host.input(), never()).submitTaskWindow(anyString(), anyString());
      verify(host.tasks())
          .openTaskWindow("jagt", "jagt", "ABC-1", null, root, LaunchMode.WORK, Rung.none());
    }
  }
}
