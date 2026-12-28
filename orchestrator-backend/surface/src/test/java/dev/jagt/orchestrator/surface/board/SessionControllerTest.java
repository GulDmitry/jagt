package dev.jagt.orchestrator.surface.board;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.surface.board.auth.AuthProperties;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SessionControllerTest {

  @ParameterizedTest
  @CsvSource({"none, false", "password, true", "oidc, true", "'', true", "typo, true"})
  void saysTheBoardSitsBehindLoginUnlessAuthIsNone(String mode, boolean login) {
    SessionController controller = new SessionController(new AuthProperties(mode, null, List.of()));

    assertThat(controller.session().login()).isEqualTo(login);
  }
}
