package dev.jagt.orchestrator.surface.board.auth;

import static dev.jagt.orchestrator.surface.board.auth.TestAuthCheckBuilder.authCheck;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.service.log.BoardUrl;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@Tag("scenario:board-security/a-mode-that-is-empty-or-unknown")
class AuthCheckModeTest {

  @Test
  void refusesEmptyModeNamingTheKeyAndTheAllowedValues() {
    List<Problem> problems = authCheck().withMode("").build(new BoardUrl("8290", "")).problems();

    assertThat(problems)
        .containsExactly(
            new Problem(
                "orchestrator.auth.mode",
                "orchestrator.auth.mode is empty: use password, oidc or none."));
  }

  @ParameterizedTest
  @ValueSource(strings = {"typo", "passwrd"})
  void refusesUnknownModeNamingTheKeyAndTheWord(String mode) {
    List<Problem> problems = authCheck().withMode(mode).build(new BoardUrl("8290", "")).problems();

    assertThat(problems)
        .containsExactly(
            new Problem(
                "orchestrator.auth.mode",
                "orchestrator.auth.mode is '" + mode + "': use password, oidc or none."));
  }

  @Test
  void startsWhenModeIsTheLiteralNone() {
    assertThat(authCheck().withMode("none").build(new BoardUrl("8290", "")).problems()).isEmpty();
  }
}
