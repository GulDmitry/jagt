package dev.jagt.orchestrator.protocol.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class PartyTest {

  @Test
  void holdsExactlyEightParties() {
    List<String> names =
        Arrays.stream(Party.class.getPermittedSubclasses()).map(Class::getSimpleName).toList();

    assertThat(names)
        .containsExactlyInAnyOrder(
            "Session", "SubAgent", "Role", "Job", "Human", "Tracker", "CodeHost", "Jagt");
  }
}
