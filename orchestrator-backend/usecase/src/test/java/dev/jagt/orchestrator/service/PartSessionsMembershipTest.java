package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.task.TaskArtifacts;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.PartRun;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PartSessionsMembershipTest {

  @TempDir private Path root;

  private final AgentWindows windows = mock(AgentWindows.class);
  private PartSessions sessions;

  @BeforeEach
  void holdsOneTaskWithPartsAndOneWithout() {
    StateService state = stateService().withRoot(root).build();
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS)
            .build()
            .withGate(g ->
                g.withParts(List.of(PartRun.declared("p1", "proj", "the endpoint", List.of())))));
    state.putTask(
        "ABC-43", TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS).build());
    when(windows.session("ABC-42")).thenReturn("jagt");
    sessions =
        new PartSessions(state, windows, mock(TaskArtifacts.class), mock(PartPointing.class));
  }

  @Test
  void taskWithPartsIsComposed() {
    assertThat(sessions.composed("ABC-42")).isTrue();
  }

  @Test
  void taskWithoutPartsIsNotComposed() {
    assertThat(sessions.composed("ABC-43")).isFalse();
  }

  @Test
  void unknownTaskIsNotComposed() {
    assertThat(sessions.composed("ABC-99")).isFalse();
  }

  @Test
  void taskHoldsItsDeclaredPart() {
    assertThat(sessions.holds("ABC-42", "p1")).isTrue();
  }

  @Test
  void taskHoldsNoPartItNeverDeclared() {
    assertThat(sessions.holds("ABC-42", "p9")).isFalse();
  }

  @Test
  void unknownTaskHoldsNoPart() {
    assertThat(sessions.holds("ABC-99", "p1")).isFalse();
  }

  @Test
  void partIsLiveWhileItsWindowRuns() {
    when(windows.running("jagt", "ABC-42~p1")).thenReturn(true);

    assertThat(sessions.live("ABC-42", PartRun.declared("p1", "proj", "the endpoint", List.of())))
        .isTrue();
  }

  @Test
  void partIsNotLiveWhenItsWindowIsClosed() {
    assertThat(sessions.live("ABC-42", PartRun.declared("p1", "proj", "the endpoint", List.of())))
        .isFalse();
  }
}
