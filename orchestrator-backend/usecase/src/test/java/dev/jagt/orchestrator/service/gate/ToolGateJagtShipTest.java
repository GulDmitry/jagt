package dev.jagt.orchestrator.service.gate;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.service.delivery.PushHold;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ToolGateJagtShipTest {

  private final ToolGate gate = new ToolGate(List.of());

  @ParameterizedTest
  @Tag("scenario:git/skipping-the-hook")
  @ValueSource(
      strings = {
        "git push origin ABC-42",
        "git push --force-with-lease origin ABC-42",
        "git add . && git commit -m x && git push origin HEAD:ABC-42"
      })
  void refusesPushNamingShipByWhereJagtShipsTheTask(String line) {
    assertThat(gate.heldRefusal(line, PushHold.JAGT_SHIPS))
        .hasValueSatisfying(reason -> assertThat(reason).contains("ship.by"));
  }

  @ParameterizedTest
  @ValueSource(strings = {"git status", "git commit -m x", "git log -1 --format=%s"})
  void allowsLineWithNoPushWhereJagtShipsTheTask(String line) {
    assertThat(gate.heldRefusal(line, PushHold.JAGT_SHIPS)).isEmpty();
  }

  @Test
  @Tag("scenario:git/skipping-the-hook")
  void refusesPushNamingTheHandBackBeforeVerificationPassed() {
    assertThat(gate.heldRefusal("git push origin ABC-42", PushHold.UNVERIFIED))
        .hasValueSatisfying(reason -> assertThat(reason).contains("REVIEW_PENDING"));
  }
}
