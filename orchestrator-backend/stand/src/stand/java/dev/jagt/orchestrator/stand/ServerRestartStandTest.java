package dev.jagt.orchestrator.stand;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class ServerRestartStandTest {

  static Stream<Arguments> restarts() {
    return Stream.of(
        Arguments.of(
            Restart.JVM, "got: remember this", (ServerHome) ServerFixtures::writeKeepingSessions),
        Arguments.of(Restart.UNIT, "resumed: 1 lines", (ServerHome) ServerFixtures::write),
        Arguments.of(Restart.UPGRADE, "resumed: 1 lines", (ServerHome) ServerFixtures::write));
  }

  @ParameterizedTest
  @MethodSource("restarts")
  void taskAndConversationAreBackWhenJagtRestarts(Restart how, String shown, ServerHome home)
      throws Exception {
    try (ServerRun server = ServerRun.start("restart-" + how, home)) {
      server.board().create("my-project", "keep working");
      await()
          .atMost(WaitCeiling.LIMIT)
          .ignoreExceptions()
          .untilAsserted(() ->
              assertThat(server.board().probe().text("/api/tasks/screen?task=keep-working"))
                  .contains("agent working"));
      server.board().say("keep-working", "remember this");
      await()
          .atMost(WaitCeiling.LIMIT)
          .untilAsserted(() ->
              assertThat(server.board().probe().text("/api/tasks/screen?task=keep-working"))
                  .contains("got: remember this"));

      server.restart(how);
      server.board().press("keep-working", "focus");

      assertThat(server.board().state().path("tasks").has("keep-working")).isTrue();
      await()
          .atMost(WaitCeiling.LIMIT)
          .untilAsserted(() ->
              assertThat(server.board().probe().text("/api/tasks/screen?task=keep-working"))
                  .contains(shown)
                  .contains("remember this"));
      server.passed();
    }
  }

  @Test
  void stateHoldsTheTaskWithItsSessionGoneWhenJagtGetsSigterm() throws Exception {
    try (ServerRun server = ServerRun.start("sigterm")) {
      server.board().create("my-project", "keep working");
      await()
          .atMost(WaitCeiling.LIMIT)
          .ignoreExceptions()
          .untilAsserted(() ->
              assertThat(server.board().probe().text("/api/tasks/screen?task=keep-working"))
                  .contains("agent working"));

      server.engine().terminate();

      JsonNode state = JsonMapper.builder().build().readTree(server.engine().inspection().state());
      assertThat(state.at("/tasks/keep-working/session/halt/kind").asString()).isEqualTo("GONE");
      server.passed();
    }
  }
}
