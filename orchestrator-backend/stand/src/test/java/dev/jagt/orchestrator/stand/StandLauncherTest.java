package dev.jagt.orchestrator.stand;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.opentest4j.TestAbortedException;

class StandLauncherTest {

  @TempDir private Path dir;

  private final StandSlots slots = new StandSlots(2);
  private final List<String> passwords = new ArrayList<>();
  private final JagtEngine jagt = mock(JagtEngine.class);
  private Function<Path, Optional<Process>> asleep;
  private final Duration poll = Duration.ofMillis(1);
  private StandEngine.Launch containerLaunch;
  private Map<String, StandEngine.Launch> launches;
  private StandTeardown teardown;
  private StandLauncher.Place place;

  @BeforeEach
  void createJagtAndPlaces() {
    JagtInspection inspection = mock(JagtInspection.class);
    when(jagt.inspection()).thenReturn(inspection);
    when(inspection.pid()).thenReturn(99L);
    when(jagt.port()).thenReturn(8123);
    when(inspection.screens()).thenReturn("");
    StandEngine.Launch hostLaunch = (_, _, _, _) -> jagt;
    containerLaunch =
        (_, _, password, _) -> {
          passwords.add(password);
          return jagt;
        };
    asleep = _ -> Optional.empty();
    launches = Map.of(StandEngine.HOST, hostLaunch, StandEngine.COMPOSE, containerLaunch);
    teardown =
        new StandTeardown(
            new StandArchive(
                dir.resolve("runs"),
                dir.resolve("recordings"),
                dir.resolve("failed"),
                (_, _) -> {},
                base ->
                    new StandTraces(base, base.resolve("claude.json"), base.resolve("projects"))),
            slots,
            new StandConsole(
                new PrintStream(OutputStream.nullOutputStream(), true, StandardCharsets.UTF_8)),
            Duration.ofSeconds(1));
    place =
        new StandLauncher.Place(
            dir.resolve("base"), Path.of(System.getProperty("stand.repo", "../..")));
  }

  @Nested
  class RootNaming {
    @Test
    void liveRunStartsUnderFreshRootWithItsMarkerNamingJagt() throws Exception {
      StandEngine engine = new StandEngine(StandEngine.HOST, _ -> false, _ -> null, launches);
      StandLauncher launcher = new StandLauncher(engine, teardown, place, asleep, poll);

      try (StandRun run = launcher.start("happy", StandMode.JUDGE, null, StandConfig.Posts.NONE)) {
        assertThat(run.site().root().getParent()).isEqualTo(dir.resolve("base").toRealPath());
        assertThat(StandRoots.named(run.site().root())).isTrue();
        assertThat(StandMarker.read(run.site().root(), 0).jagtPid()).isEqualTo(99);
        assertThat(StandMarker.read(run.site().root(), 0).scenario()).isEqualTo("happy/judge");
        assertThat(run.site().root().resolve("jagt.yml")).exists();
        assertThat(run.site().root().resolve("recording.jsonl")).doesNotExist();
      }
    }

    @Test
    void secondRunUnderTheSameBaseTakesAnotherRoot() throws Exception {
      StandEngine engine = new StandEngine(StandEngine.HOST, _ -> false, _ -> null, launches);
      StandLauncher launcher = new StandLauncher(engine, teardown, place, asleep, poll);

      try (StandRun first = launcher.start("happy", StandMode.JUDGE, null, StandConfig.Posts.NONE);
          StandRun second =
              launcher.start("happy", StandMode.JUDGE, null, StandConfig.Posts.NONE)) {
        assertThat(first.site().root()).isNotEqualTo(second.site().root());
      }
    }

    @Test
    void rootNameIsNotTakenAgainOnceItsFolderIsGone() throws Exception {
      StandEngine engine = new StandEngine(StandEngine.HOST, _ -> false, _ -> null, launches);
      StandLauncher launcher = new StandLauncher(engine, teardown, place, asleep, poll);
      Path gone;
      try (StandRun first =
          launcher.start("happy", StandMode.JUDGE, null, StandConfig.Posts.NONE)) {
        gone = first.site().root();
      }

      try (StandRun second =
          launcher.start("happy", StandMode.JUDGE, null, StandConfig.Posts.NONE)) {
        assertThat(second.site().root().getFileName()).isNotEqualTo(gone.getFileName());
      }
    }
  }

  @Nested
  class RunStartAndMarkers {
    @Test
    void replayedRunPlacesItsRecordingWithTheHostsAppUrl() throws Exception {
      Path recording = Files.writeString(dir.resolve("kept.jsonl"), "{\"url\":\"{app}\"}");
      StandEngine engine = new StandEngine(StandEngine.HOST, _ -> false, _ -> null, launches);
      StandLauncher launcher = new StandLauncher(engine, teardown, place, asleep, poll);

      try (StandRun run =
          launcher.start("happy", StandMode.JUDGE, recording, StandConfig.Posts.NONE)) {
        assertThat(Files.readString(run.site().root().resolve("recording.jsonl")))
            .startsWith("{\"url\":\"http://127.0.0.1:")
            .endsWith("/app\"}");
      }
    }

    @Test
    void containerRunGetsPasswordHashAndItsMarkerNamesTheContainer() throws Exception {
      StandEngine engine = new StandEngine(StandEngine.COMPOSE, _ -> true, _ -> "set", launches);
      StandLauncher launcher = new StandLauncher(engine, teardown, place, asleep, poll);

      try (StandRun run = launcher.start("happy", StandMode.JUDGE, null, StandConfig.Posts.NONE)) {
        assertThat(run.site().root().resolve("password-hash")).content().startsWith("$2");
        assertThat(passwords).singleElement().asString().isNotEmpty();
        assertThat(StandMarker.read(run.site().root(), 0).container())
            .isEqualTo(run.site().root().getFileName().toString());
      }
    }

    @Test
    void serverRunWritesItsFixturesStartsTheEngineAndMarksTheRun() throws Exception {
      StandEngine engine =
          new StandEngine(
              StandEngine.COMPOSE,
              _ -> true,
              _ -> null,
              Map.of(StandEngine.COMPOSE, containerLaunch));
      StandLauncher launcher = new StandLauncher(engine, teardown, place, asleep, poll);

      try (ServerRun run = launcher.server("server")) {
        assertThat(run.root().resolve("origin.git")).isDirectory();
        assertThat(run.root().resolve("jagt.yml")).exists();
        assertThat(passwords).singleElement().asString().isNotEmpty();
        assertThat(StandMarker.read(run.root(), 0).container())
            .isEqualTo(run.root().getFileName().toString());
        assertThat(StandMarker.read(run.root(), 0).jagtPid()).isEqualTo(99);
      }
    }

    @Test
    void serverRunHasItsOwnTmuxFolderSoTmuxNeverFallsBackToTheMachinesSocket() throws Exception {
      StandEngine engine =
          new StandEngine(
              StandEngine.COMPOSE,
              _ -> true,
              _ -> null,
              Map.of(StandEngine.COMPOSE, containerLaunch));
      StandLauncher launcher = new StandLauncher(engine, teardown, place, asleep, poll);

      try (ServerRun run = launcher.server("server")) {
        assertThat(run.root().resolve("tmux")).isDirectory();
      }
    }
  }

  @Nested
  class SlotAndFailure {
    @Test
    void jagtThatFailsToStartKeepsTheRootMarkedFailedAndFreesTheSlot() {
      StandEngine engine =
          new StandEngine(
              StandEngine.HOST,
              _ -> false,
              _ -> null,
              Map.of(
                  StandEngine.HOST,
                  (_, _, _, _) -> {
                    throw new StandFailure("jagt did not come up");
                  }));
      StandLauncher launcher = new StandLauncher(engine, teardown, place, asleep, poll);

      assertThatThrownBy(
              () -> launcher.start("happy", StandMode.JUDGE, null, StandConfig.Posts.NONE))
          .isInstanceOf(StandFailure.class)
          .hasMessageContaining("stand run happy did not start; kept ")
          .hasMessageContaining(", evidence in ")
          .hasMessageContaining("failed/happy-judge-jagt-stand-")
          .hasCauseInstanceOf(StandFailure.class);
      assertThat(dir.resolve("base").toFile().listFiles())
          .singleElement()
          .satisfies(root -> assertThat(StandMarker.read(root.toPath(), 0).failed()).isTrue());
      assertThatCode(
              () -> {
                slots.take();
                slots.take();
              })
          .doesNotThrowAnyException();
    }

    @Test
    void containerEngineWithoutDockerSkipsTheRunAndFreesTheSlot() {
      StandEngine engine = new StandEngine(StandEngine.COMPOSE, _ -> false, _ -> null, launches);
      StandLauncher launcher = new StandLauncher(engine, teardown, place, asleep, poll);

      assertThatThrownBy(
              () -> launcher.start("happy", StandMode.JUDGE, null, StandConfig.Posts.NONE))
          .isInstanceOf(TestAbortedException.class);
      assertThatCode(
              () -> {
                slots.take();
                slots.take();
              })
          .doesNotThrowAnyException();
    }

    @Test
    void serverRunThatFailsToStartKeepsTheRootMarkedFailedAndFreesTheSlot() {
      StandEngine engine =
          new StandEngine(
              StandEngine.HOST,
              _ -> false,
              _ -> null,
              Map.of(
                  StandEngine.HOST,
                  (_, _, _, _) -> {
                    throw new StandFailure("jagt did not come up");
                  }));
      StandLauncher launcher = new StandLauncher(engine, teardown, place, asleep, poll);

      assertThatThrownBy(() -> launcher.server("server"))
          .isInstanceOf(StandFailure.class)
          .hasMessageContaining("server run server did not start; kept ")
          .hasMessageContaining(", evidence in ")
          .hasMessageContaining("failed/server-jagt-stand-");
      assertThat(dir.resolve("base").toFile().listFiles())
          .singleElement()
          .satisfies(root -> assertThat(StandMarker.read(root.toPath(), 0).failed()).isTrue());
      assertThatCode(slots::take).doesNotThrowAnyException();
      assertThatCode(slots::take).doesNotThrowAnyException();
    }

    @Test
    void runReadingTheRootIsSkippedOnKindAndFreesTheSlot() {
      StandEngine engine =
          new StandEngine(
              StandEngine.KIND, _ -> true, _ -> null, Map.of(StandEngine.KIND, containerLaunch));
      StandLauncher launcher = new StandLauncher(engine, teardown, place, asleep, poll);

      assertThatThrownBy(
              () -> launcher.start("happy", StandMode.JUDGE, null, StandConfig.Posts.NONE))
          .isInstanceOf(TestAbortedException.class)
          .hasMessageContaining("happy reads the run's root");
      assertThatCode(
              () -> {
                slots.take();
                slots.take();
              })
          .doesNotThrowAnyException();
    }

    @Test
    void serverRunWithoutDockerSkipsAndLeavesNoRoot() {
      StandEngine engine = new StandEngine(StandEngine.COMPOSE, _ -> false, _ -> null, launches);
      StandLauncher launcher = new StandLauncher(engine, teardown, place, asleep, poll);

      assertThatThrownBy(() -> launcher.server("server")).isInstanceOf(TestAbortedException.class);
      assertThat(dir.resolve("base")).doesNotExist();
    }
  }
}
