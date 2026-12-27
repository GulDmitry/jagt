package dev.jagt.orchestrator.service;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.service.ConfigFile.NotificationsConfig.RouteDef;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class ConfigFileExpiresWindowTest {

  @Test
  void routeWindowIsTheWrittenDuration() {
    RouteDef route = new RouteDef("chat", "t", "x", null, "20m");

    assertThat(route.expiresWindow()).contains(Duration.ofMinutes(20));
  }

  @ParameterizedTest
  @NullSource
  @ValueSource(strings = {" ", "0s", "-5m", "soon"})
  void routeWindowIsEmptyWhereNoPositiveDurationIsWritten(String expires) {
    RouteDef route = new RouteDef("chat", "t", "x", null, expires);

    assertThat(route.expiresWindow()).isEmpty();
  }
}
