package dev.jagt.orchestrator.job.checker;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.task.acceptance.AcceptanceEnding;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CheckerRecordsTest {

  @TempDir private Path root;

  private CheckerRecords records;

  @BeforeEach
  void recordsOverVerdictsOnDisk() {
    OrchestratorPaths paths =
        new OrchestratorPaths(
            OrchestratorProperties.defaults()
                .withRoot(root.toString())
                .withStateFile(root.resolve("state.json").toString()),
            FakeHost.machine());
    records =
        new CheckerRecords(
            paths.markerPaths(),
            paths.olderPlacements(),
            Clock.fixed(Instant.ofEpochMilli(9), ZoneOffset.UTC),
            "acceptance");
  }

  @Test
  void readsTheVerdictsAnOlderVersionKeptUnderTheQaNameAndWritesThemUnderTheNewOne()
      throws Exception {
    Files.writeString(root.resolve("qa-verdicts"), "ABC-42\td1\tabc123\tNOT_MET\t7\n");

    AcceptanceEnding ending = records.latest("ABC-42").orElseThrow().ending();
    records.put("ABC-43", "d2", "def456", AcceptanceEnding.PASSED, "");

    assertThat(ending).isEqualTo(AcceptanceEnding.NOT_MET);
    assertThat(Files.readAllLines(root.resolve("acceptance-verdicts")))
        .hasSize(2)
        .first()
        .asString()
        .startsWith("ABC-42\td1\tabc123\tNOT_MET");
  }

  @Test
  void forgetsTheOldestTasksPastItsWindowAndKeepsTheNewest() throws Exception {
    Files.writeString(
        root.resolve("acceptance-verdicts"),
        "OLD-1\td1\tabc123\tNOT_MET\t7\n"
            + "ABC-42\td1\tabc123\tNOT_MET\t7\n".repeat(3000)
            + "ABC-43\td2\tdef456\tPASSED\t8\n");

    assertThat(records.latest("OLD-1")).isEmpty();
    assertThat(records.latest("ABC-43")).isPresent();
  }

  @Test
  void writesTaskAgainLastSoTheWindowKeepsTheNewestCheck() throws Exception {
    Files.writeString(
        root.resolve("acceptance-verdicts"),
        "ABC-42\td1\tabc123\tNOT_MET\t7\nABC-43\td2\tdef456\tPASSED\t8\n");

    records.put("ABC-42", "d3", "fed789", AcceptanceEnding.PASSED, "");

    assertThat(Files.readAllLines(root.resolve("acceptance-verdicts")))
        .last()
        .asString()
        .startsWith("ABC-42\td3");
  }

  @Test
  void keepsTheEnvironmentUrlOfTheCheckInItsRecord() {
    records.put("ABC-42", "d1", "abc123", AcceptanceEnding.NOT_MET, "https://dev.example.test");

    assertThat(records.latest("ABC-42").orElseThrow().url()).isEqualTo("https://dev.example.test");
  }

  @Test
  void readsNoUrlWhereTheFileWasWrittenBeforeTheUrlWasKept() throws Exception {
    Files.writeString(root.resolve("acceptance-verdicts"), "ABC-42\td1\tabc123\tNOT_MET\t7\n");

    assertThat(records.latest("ABC-42").orElseThrow().url()).isEmpty();
  }
}
