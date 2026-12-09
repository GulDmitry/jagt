package dev.jagt.orchestrator.port.host.layout;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.host.Layout;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class OlderPlacementsTest {

  private final Layout layout = new Layout(Path.of("/d"), null);
  private final MarkerPaths markers = new MarkerPaths(layout);
  private final OlderPlacements older =
      new OlderPlacements(layout, markers, new RecordPaths(layout), new TaskPaths(layout));

  @Test
  void placesEachFileOfAnOlderFlatFolderIntoItsHomeAndLeavesTheTokenBehind() {
    assertThat(older.placed())
        .containsEntry("state.json", Path.of("/d/jagt/state.json"))
        .containsEntry("state.json.bak", Path.of("/d/jagt/state.json.bak"))
        .containsEntry("interactions.jsonl.1", Path.of("/d/records/interactions.jsonl.1"))
        .containsEntry("stops-reviewed.jsonl", Path.of("/d/records/stops-reviewed.jsonl"))
        .doesNotContainKey("master-token");
  }

  @Test
  void placesCheckerVerdictsBesideTheStateAndLeavesOtherFilesAlone() {
    assertThat(older.placedVerdicts("qa-verdicts")).isEqualTo(Path.of("/d/jagt/qa-verdicts"));
    assertThat(older.placedVerdicts("notes.txt")).isNull();
  }

  @Test
  void readsTheVerdictsOfTheRoleCalledQaFromItsOldName() {
    assertThat(older.legacyQaVerdicts()).isEqualTo(Path.of("/d/jagt/qa-verdicts"));
  }

  @ParameterizedTest
  @CsvSource({
    "plan-baselines,ABC-1.md,/d/tasks/ABC-1/plan-baseline.md",
    "ticket-texts,ABC-1.md,/d/tasks/ABC-1/ticket-text.md",
    "repos,web,/d/projects/web",
    "logs,jagt-backend.log,/d/logs/jagt-backend.log",
    "memory,routing.md,/d/memory/routing.md",
    "archive,2026-ABC-1,/d/archive/2026-ABC-1"
  })
  void placesEachEntryOfAnOlderFolderIntoTheTaskOrFolderItBelongsTo(
      String folder, String entry, String expected) {
    assertThat(older.placedEntries().getOrDefault(folder, _ -> Path.of("/none")).apply(entry))
        .isEqualTo(Path.of(expected));
  }
}
