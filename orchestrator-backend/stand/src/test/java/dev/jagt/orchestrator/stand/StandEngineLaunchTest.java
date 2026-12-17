package dev.jagt.orchestrator.stand;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StandEngineLaunchTest {

  @Test
  void hostEngineLaunchesJagtOnTheHostAndNeverAnImage(@TempDir Path root) {
    JagtEngine onHost = mock(JagtEngine.class);
    List<Integer> ports = new ArrayList<>();
    StandEngine engine =
        new StandEngine(
            StandEngine.HOST,
            _ -> false,
            _ -> null,
            Map.of(
                StandEngine.HOST,
                (_, port, _, _) -> {
                  ports.add(port);
                  return onHost;
                },
                StandEngine.COMPOSE,
                (_, _, _, _) -> {
                  throw new StandFailure("container launched");
                }));

    try (JagtEngine started = engine.start(root, 8123, "")) {

      assertThat(started).isSameAs(onHost);
      assertThat(ports).containsExactly(8123);
      assertThat(engine.topology().image()).isFalse();
    }
  }

  @Test
  void composeEngineLaunchesJagtInTheContainerWithPasswordAndItsRunEnvironment(@TempDir Path root) {
    JagtEngine inside = mock(JagtEngine.class);
    List<String> passwords = new ArrayList<>();
    List<Map<String, String>> environments = new ArrayList<>();
    StandEngine engine =
        new StandEngine(
            StandEngine.COMPOSE,
            _ -> true,
            name -> "ANTHROPIC_API_KEY".equals(name) ? "key-value" : null,
            Map.of(
                StandEngine.HOST,
                (_, _, _, _) -> {
                  throw new StandFailure("host launched");
                },
                StandEngine.COMPOSE,
                (_, _, password, env) -> {
                  passwords.add(password);
                  environments.add(env);
                  return inside;
                }));

    try (JagtEngine started = engine.start(root, 8123, "pw")) {

      assertThat(started).isSameAs(inside);
      assertThat(passwords).containsExactly("pw");
      assertThat(environments)
          .containsExactly(
              Map.of(
                  "JAGT_PORT",
                  "8123",
                  "JAGT_STAND_ROOT",
                  root.toString(),
                  "ANTHROPIC_API_KEY",
                  "key-value"));
      assertThat(engine.topology().image()).isTrue();
    }
  }

  @Test
  void composeEngineLeavesTheHostPortToDockerSoNoParallelRunCanTakeIt(@TempDir Path root) {
    List<Map<String, String>> environments = new ArrayList<>();
    StandEngine engine =
        new StandEngine(
            StandEngine.COMPOSE,
            _ -> true,
            _ -> null,
            Map.of(
                StandEngine.COMPOSE,
                (_, _, _, env) -> {
                  environments.add(env);
                  return mock(JagtEngine.class);
                }));

    engine.start(root, engine.topology().hostPort(), "pw");

    assertThat(environments.get(0)).doesNotContainKey("JAGT_PORT");
  }

  @Test
  void kindEngineLaunchesJagtInTheCluster(@TempDir Path root) {
    JagtEngine pod = mock(JagtEngine.class);
    StandEngine engine =
        new StandEngine(
            StandEngine.KIND, _ -> true, _ -> null, Map.of(StandEngine.KIND, (_, _, _, _) -> pod));

    try (JagtEngine started = engine.start(root, 8123, "pw")) {

      assertThat(started).isSameAs(pod);
    }
  }
}
