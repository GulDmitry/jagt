package dev.jagt.orchestrator.stand;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JagtProcessTest {

  @Test
  void theFirstJagtsOutputAndBackendLogAreKeptBesideTheSecondsBeforeItStarts(@TempDir Path root)
      throws Exception {
    Files.writeString(root.resolve("jagt.out"), "first out");
    Files.writeString(root.resolve("jagt-backend.log"), "first log");

    RunOutputs.keep(root);

    assertThat(root.resolve("jagt.out")).doesNotExist();
    assertThat(root.resolve("jagt-backend.log")).doesNotExist();
    assertThat(root.resolve("jagt.out.before-restart")).hasContent("first out");
    assertThat(root.resolve("jagt-backend.log.before-restart")).hasContent("first log");
  }

  @Test
  void keepsNothingWhenTheFirstJagtWroteNoBackendLog(@TempDir Path root) throws Exception {
    Files.writeString(root.resolve("jagt.out"), "first out");

    RunOutputs.keep(root);

    assertThat(root.resolve("jagt-backend.log.before-restart")).doesNotExist();
  }

  @Test
  void theEvidenceOfFailedRunHoldsBothJagtsOutput(@TempDir Path dir) throws Exception {
    Path root = Files.createDirectories(dir.resolve("run"));
    Files.writeString(root.resolve("jagt.out.before-restart"), "first out");
    Files.writeString(root.resolve("jagt.out"), "second out");

    Path kept = StandEvidence.keep(root, "mutation-restart-mid-turn/judge", dir.resolve("failed"));

    assertThat(kept.resolve("jagt.out.before-restart")).hasContent("first out");
    assertThat(kept.resolve("jagt.out")).hasContent("second out");
  }

  @Test
  void stateIsTheFileJagtLeftInItsDataFolder(@TempDir Path root) throws Exception {
    Files.createDirectories(root.resolve("jagt"));
    Files.writeString(root.resolve("jagt/state.json"), "{\"tasks\":{}}");

    try (var jagt =
        new JagtProcess(
            root,
            8123,
            mock(StandBoard.class),
            (_, _) -> mock(Process.class),
            Duration.ZERO,
            new StandConsole(new PrintStream(OutputStream.nullOutputStream(), false, UTF_8)))) {

      String state = jagt.inspection().state();

      assertThat(state).isEqualTo("{\"tasks\":{}}");
    }
  }

  @Test
  void stateFailsNamingTheFileWhenJagtLeftNone(@TempDir Path root) {
    try (var jagt =
        new JagtProcess(
            root,
            8123,
            mock(StandBoard.class),
            (_, _) -> mock(Process.class),
            Duration.ZERO,
            new StandConsole(new PrintStream(OutputStream.nullOutputStream(), false, UTF_8)))) {

      assertThatThrownBy(jagt.inspection()::state)
          .isInstanceOf(StandFailure.class)
          .hasMessageContaining(root.resolve("jagt/state.json").toString());
    }
  }
}
