package dev.jagt.orchestrator.surface.board.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

class AuthPropertiesTest {

  @Test
  void keepsAnEmptyModeEmptyInsteadOfTheDefault() {
    Binder binder =
        new Binder(new MapConfigurationPropertySource(Map.of("orchestrator.auth.mode", "")));

    AuthProperties auth = binder.bind("orchestrator.auth", AuthProperties.class).get();

    assertThat(auth.mode()).isEmpty();
    assertThat(auth.parsedMode()).isEmpty();
    assertThat(auth.loginRequired()).isTrue();
  }

  @Test
  void readsTheLiteralNoneAsNone() {
    Binder binder =
        new Binder(new MapConfigurationPropertySource(Map.of("orchestrator.auth.mode", "none")));

    AuthProperties auth = binder.bind("orchestrator.auth", AuthProperties.class).get();

    assertThat(auth.parsedMode()).contains(AuthProperties.Mode.NONE);
    assertThat(auth.loginRequired()).isFalse();
  }
}
