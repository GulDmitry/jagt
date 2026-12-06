package dev.jagt.orchestrator.stand;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.opentest4j.TestAbortedException;

class StandEngineTest {

  private final StandEngine.Launch launch = (_, _, _, _) -> mock(JagtEngine.class);
  private final Map<String, StandEngine.Launch> launchers =
      Map.of(StandEngine.HOST, launch, StandEngine.COMPOSE, launch, StandEngine.KIND, launch);

  @Nested
  class EnginePortsAndMarkers {
    @Test
    void composeEngineAsksDockerForTheHostPortAndHostEngineProbesOne() {
      StandEngine compose = new StandEngine(StandEngine.COMPOSE, _ -> true, _ -> null, launchers);
      StandEngine host = new StandEngine(StandEngine.HOST, _ -> true, _ -> null, launchers);

      assertThat(compose.topology().hostPort()).isZero();
      assertThat(host.topology().hostPort()).isGreaterThan(1023);
    }

    @Test
    void publicBoardPortIsTheProbedOneElseTheImagesOwn() {
      StandEngine engine = new StandEngine(StandEngine.COMPOSE, _ -> true, _ -> null, launchers);

      assertThat(engine.topology().publicPort(8123)).isEqualTo(8123);
      assertThat(engine.topology().publicPort(0)).isEqualTo(8290);
    }

    @Test
    void kindSeesItsFixturesUnderTheVolumeAndTheImagePort(@TempDir Path root) {
      StandEngine engine = new StandEngine(StandEngine.KIND, _ -> true, _ -> null, launchers);

      assertThat(engine.topology().inside(root)).isEqualTo(Path.of("/data/stand"));
      assertThat(engine.topology().insidePort(40_123)).isEqualTo(8290);
    }

    @Test
    void hostSeesItsRootAndItsOwnPort(@TempDir Path root) {
      StandEngine engine = new StandEngine(StandEngine.HOST, _ -> true, _ -> null, launchers);

      assertThat(engine.topology().inside(root)).isEqualTo(root);
      assertThat(engine.topology().insidePort(40_123)).isEqualTo(40_123);
      assertThat(engine.topology().image()).isFalse();
    }

    @Test
    void markerNamesTheContainerUnderComposeAndTheClusterUnderKind(@TempDir Path dir) {
      Path root = dir.resolve("jagt-stand-41-1");
      StandMarker marker = StandMarker.started("server");

      StandMarker compose =
          new StandEngine(StandEngine.COMPOSE, _ -> true, _ -> null, launchers)
              .topology()
              .mark(marker, root);
      StandMarker kind =
          new StandEngine(StandEngine.KIND, _ -> true, _ -> null, launchers)
              .topology()
              .mark(marker, root);
      StandMarker host =
          new StandEngine(StandEngine.HOST, _ -> true, _ -> null, launchers)
              .topology()
              .mark(marker, root);

      assertThat(compose.container()).isEqualTo("jagt-stand-41-1");
      assertThat(compose.cluster()).isEmpty();
      assertThat(kind.cluster()).isEqualTo("jagt-stand-41-1");
      assertThat(kind.container()).isEmpty();
      assertThat(host).isEqualTo(marker);
    }
  }

  @Nested
  class CredentialRules {
    @Test
    void imageRunWithNeitherClaudeCredentialFailsNamingBothVariables() {
      StandEngine engine = new StandEngine(StandEngine.COMPOSE, _ -> true, _ -> null, launchers);

      assertThatThrownBy(engine.preconditions()::needsCredential)
          .isInstanceOf(StandFailure.class)
          .hasMessageContaining("CLAUDE_CODE_OAUTH_TOKEN or ANTHROPIC_API_KEY");
    }

    @Test
    void imageRunWithOneClaudeCredentialIsReady() {
      StandEngine engine =
          new StandEngine(
              StandEngine.COMPOSE,
              _ -> true,
              name -> "ANTHROPIC_API_KEY".equals(name) ? "set" : null,
              launchers);

      assertThatCode(engine.preconditions()::needsCredential).doesNotThrowAnyException();
    }

    @Test
    void hostRunNeedsNoCredentialVariable() {
      StandEngine engine = new StandEngine(StandEngine.HOST, _ -> false, _ -> null, launchers);

      assertThatCode(engine.preconditions()::needsCredential).doesNotThrowAnyException();
    }
  }

  @Nested
  class ScenarioEngineChoice {
    @Test
    void scenarioReadingTheRootIsSkippedOnKind() {
      StandEngine engine = new StandEngine(StandEngine.KIND, _ -> true, _ -> null, launchers);

      assertThatThrownBy(() -> engine.preconditions().needsRoot("happy-path"))
          .isInstanceOf(TestAbortedException.class)
          .hasMessageContaining("happy-path reads the run's root");
    }

    @Test
    void scenarioReadingTheRootRunsOnCompose() {
      StandEngine engine = new StandEngine(StandEngine.COMPOSE, _ -> true, _ -> null, launchers);

      engine.preconditions().needsRoot("happy-path");

      assertThat(engine.topology().sharesRoot()).isTrue();
    }

    @Test
    void runWithFakeGhBesideJagtSkipsOnAnyEngineButHost() {
      StandEngine compose = new StandEngine(StandEngine.COMPOSE, _ -> true, _ -> null, launchers);

      assertThatThrownBy(() -> compose.preconditions().needsHost("code-review-own"))
          .isInstanceOf(TestAbortedException.class);
    }

    @Test
    void runWithFakeGhBesideJagtRunsOnTheHostEngine() {
      StandEngine host = new StandEngine(StandEngine.HOST, _ -> true, _ -> null, launchers);

      assertThatCode(() -> host.preconditions().needsHost("code-review-own"))
          .doesNotThrowAnyException();
    }
  }

  @Nested
  class EngineSkipRules {
    @Test
    void skipsWithOneSentenceWhenDockerIsAbsent(@TempDir Path root) {
      StandEngine engine = new StandEngine(StandEngine.COMPOSE, _ -> false, _ -> null, launchers);

      assertThatThrownBy(() -> engine.start(root, 1, ""))
          .isInstanceOf(TestAbortedException.class)
          .hasMessage(
              "docker is absent on this machine, so the stand run is skipped;"
                  + " -Pengine=host runs it on the host");
    }

    @Test
    void kindSkipsNamingTheToolItLacks(@TempDir Path root) {
      List<String> asked = new ArrayList<>();
      StandEngine engine =
          new StandEngine(
              StandEngine.KIND,
              tool -> {
                asked.add(tool);
                return !"kubectl".equals(tool);
              },
              _ -> null,
              launchers);

      assertThatThrownBy(() -> engine.start(root, 1, ""))
          .isInstanceOf(TestAbortedException.class)
          .hasMessageStartingWith("kubectl is absent");
      assertThat(asked).containsExactly("docker", "kind", "kubectl");
    }

    @Test
    void hostNeedsNoTool(@TempDir Path root) {
      StandEngine engine = new StandEngine(StandEngine.HOST, _ -> false, _ -> null, launchers);

      assertThat(engine.start(root, 1, "")).isNotNull();
    }

    @Test
    void refusesAnEngineNobodyBuiltNamingTheThree(@TempDir Path root) {
      StandEngine engine = new StandEngine("vm", _ -> true, _ -> null, launchers);

      assertThatThrownBy(() -> engine.start(root, 1, ""))
          .isInstanceOf(StandFailure.class)
          .hasMessage("unknown stand.engine vm: host, compose or kind");
    }
  }
}
