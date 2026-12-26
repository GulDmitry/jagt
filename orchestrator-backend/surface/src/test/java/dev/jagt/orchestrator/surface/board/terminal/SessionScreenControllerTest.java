package dev.jagt.orchestrator.surface.board.terminal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.SessionScreens;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class SessionScreenControllerTest {

  private final SessionScreens screens = mock(SessionScreens.class);
  private final SessionScreenController api = new SessionScreenController(screens);

  @Test
  void liveWindowWithBlankScreenIsHeldNotMissing() {
    when(screens.screen("a1")).thenReturn(new Reading.Read<>(""));

    assertThat(api.screen("a1")).isEqualTo(new SessionScreenController.Screen(true, ""));
  }

  @Test
  void sessionNoWindowHoldsIsNotHeld() {
    when(screens.screen("a1")).thenReturn(new Reading.Gone<>());

    assertThat(api.screen("a1")).isEqualTo(new SessionScreenController.Screen(false, ""));
  }

  @Test
  @Tag("scenario:session-stream/a-window-cannot-be-read")
  void refusesTheScreenOfUnreadableWindowRatherThanShowingItEmpty() {
    when(screens.screen("a1")).thenReturn(new Reading.Unreadable<>(Observation.Cause.FAILED));

    assertThatIllegalStateException().isThrownBy(() -> api.screen("a1"));
  }
}
