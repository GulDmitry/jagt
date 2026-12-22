package dev.jagt.orchestrator.surface.board.terminal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.SessionScreens;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SessionScreenControllerTest {

  private final SessionScreens screens = mock(SessionScreens.class);
  private final SessionScreenController api = new SessionScreenController(screens);

  @Test
  void liveWindowWithBlankScreenIsHeldNotMissing() {
    when(screens.screen("a1")).thenReturn(Optional.of(""));

    assertThat(api.screen("a1")).isEqualTo(new SessionScreenController.Screen(true, ""));
  }

  @Test
  void sessionNoWindowHoldsIsNotHeld() {
    when(screens.screen("a1")).thenReturn(Optional.empty());

    assertThat(api.screen("a1")).isEqualTo(new SessionScreenController.Screen(false, ""));
  }
}
