package dev.jagt.orchestrator.surface.board.terminal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.scenario.OpenedWindows;
import dev.jagt.orchestrator.surface.board.task.TaskRefs;
import dev.jagt.orchestrator.surface.board.task.TypedLineController;
import dev.jagt.orchestrator.task.observe.Reading;
import org.junit.jupiter.api.Test;

class WindowsControllerTest {

  private final OpenedWindows windows = mock(OpenedWindows.class);
  private final WindowsController api = new WindowsController(windows);

  @Test
  void showsTheScreenOfAnOpenWindow() {
    when(windows.screen("login")).thenReturn(new Reading.Read<>("$ prompt"));

    assertThat(api.screen("login")).isEqualTo(new SessionScreenController.Screen(true, "$ prompt"));
  }

  @Test
  void showsNoScreenForTheWindowThatIsClosed() {
    when(windows.screen("login")).thenReturn(new Reading.Gone<>());

    assertThat(api.screen("login")).isEqualTo(new SessionScreenController.Screen(false, ""));
  }

  @Test
  void saysTheStrippedLineToTheWindow() {
    when(windows.say("login", "yes")).thenReturn("Said to login.");

    assertThat(api.say("login", new TypedLineController.LineRequest(" yes ")).message())
        .isEqualTo("Said to login.");
  }

  @Test
  void namesNoTaskWhenLineIsSaidToWindow() {
    when(windows.say("login", "yes")).thenReturn("Said to login.");

    assertThat(api.say("login", new TypedLineController.LineRequest("yes")).about())
        .isEqualTo(TaskRefs.Ref.none());
  }

  @Test
  void refusesToSayNothingToTheWindow() {
    assertThatThrownBy(() -> api.say("login", new TypedLineController.LineRequest("  ")))
        .isInstanceOf(IllegalArgumentException.class);
    verifyNoInteractions(windows);
  }
}
