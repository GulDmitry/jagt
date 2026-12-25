package dev.jagt.orchestrator.service.launch.pending;

import static dev.jagt.orchestrator.service.TestOrchestratorPathsBuilder.orchestratorPaths;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.launch.PendingStarts;
import dev.jagt.orchestrator.service.role.HeaderChips.HeaderChip;
import dev.jagt.orchestrator.service.role.HeaderChips.Kind;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.launch.LaunchRequest;
import dev.jagt.orchestrator.task.launch.PendingStart.Placement;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

class PendingStartChipsTest {

  private final StateService state = mock(StateService.class);

  @Test
  void oneBrokenMarkNamesEveryInterruptedStartWithItsInstructions(@TempDir Path root) {
    var paths = orchestratorPaths().withRoot(root).build();
    var before = new PendingStarts(paths.markerPaths(), new JsonMapper(), new FakeClock());
    before.begin(
        "ABC-42", LaunchRequest.of("ABC-42").withNotes("tighten the parser"), Placement.PLACED);
    before.begin(
        "start-1", LaunchRequest.defaults().withNotes("rename the widget"), Placement.PLACED);
    when(state.tasks()).thenReturn(Map.of());

    var chips =
        new PendingStartChips(
                new PendingStarts(paths.markerPaths(), new JsonMapper(), new FakeClock()), state)
            .chips();

    assertThat(chips).hasSize(1);
    HeaderChip mark = chips.getFirst();
    assertThat(mark.key()).isEqualTo("start-interrupted");
    assertThat(mark.kind()).isEqualTo(Kind.BAD);
    assertThat(mark.detail())
        .contains("ABC-42: ABC-42 tighten the parser")
        .contains("start-1: rename the widget");
  }

  @Test
  @Tag("scenario:shutdown/a-held-start-comes-to-nothing")
  void aHeldStartTheLateRunFailedNamesItsCauseBesideItsInstructions(@TempDir Path root) {
    var paths = orchestratorPaths().withRoot(root).build();
    var starts = new PendingStarts(paths.markerPaths(), new JsonMapper(), new FakeClock());
    starts.waits(
        "ABC-42",
        LaunchRequest.of("ABC-42").withNotes("tighten the parser"),
        Placement.PLACED,
        "waits for memory");
    starts.failed(starts.waiting().getFirst(), "unknown project shop");
    when(state.tasks()).thenReturn(Map.of());

    var chips = new PendingStartChips(starts, state).chips();

    assertThat(chips).hasSize(1);
    assertThat(chips.getFirst().key()).isEqualTo("start-interrupted");
    assertThat(chips.getFirst().detail())
        .isEqualTo("ABC-42: failed, unknown project shop: ABC-42 tighten the parser");
  }

  @Test
  @Tag("scenario:board-verbs/a-start-held-for-memory")
  void aStartHeldForMemoryIsOneNoteNamingItsReasonAndNotAnInterruptedStart(@TempDir Path root) {
    var paths = orchestratorPaths().withRoot(root).build();
    new PendingStarts(paths.markerPaths(), new JsonMapper(), new FakeClock())
        .waits("ABC-42", LaunchRequest.of("ABC-42"), Placement.PLACED, "waits for memory: 2048 MB");
    when(state.tasks()).thenReturn(Map.of());

    var chips =
        new PendingStartChips(
                new PendingStarts(paths.markerPaths(), new JsonMapper(), new FakeClock()), state)
            .chips();

    assertThat(chips).hasSize(1);
    assertThat(chips.getFirst().key()).isEqualTo("start-waiting");
    assertThat(chips.getFirst().kind()).isEqualTo(Kind.NOTE);
    assertThat(chips.getFirst().detail()).isEqualTo("ABC-42: waits for memory: 2048 MB");
  }

  @Test
  void theMarkEndsWhenRealTaskHoldsTheKey(@TempDir Path root) {
    var paths = orchestratorPaths().withRoot(root).build();
    new PendingStarts(paths.markerPaths(), new JsonMapper(), new FakeClock())
        .begin("ABC-42", LaunchRequest.of("ABC-42"), Placement.PLACED);
    when(state.tasks()).thenReturn(Map.of("abc-42", mock(TaskState.class)));

    var chips =
        new PendingStartChips(
                new PendingStarts(paths.markerPaths(), new JsonMapper(), new FakeClock()), state)
            .chips();

    assertThat(chips).isEmpty();
  }

  @Test
  void noMarkWhenNothingWasCutShort(@TempDir Path root) {
    var paths = orchestratorPaths().withRoot(root).build();
    when(state.tasks()).thenReturn(Map.of());

    var chips =
        new PendingStartChips(
                new PendingStarts(paths.markerPaths(), new JsonMapper(), new FakeClock()), state)
            .chips();

    assertThat(chips).isEmpty();
  }

  @Test
  void instructionsOfThreeHundredCharactersStayWholeAndOneMoreIsCut(@TempDir Path root) {
    var paths = orchestratorPaths().withRoot(root).build();
    var before = new PendingStarts(paths.markerPaths(), new JsonMapper(), new FakeClock());
    before.begin("start-1", LaunchRequest.defaults().withNotes("x".repeat(300)), Placement.PLACED);
    before.begin("start-2", LaunchRequest.defaults().withNotes("y".repeat(301)), Placement.PLACED);
    when(state.tasks()).thenReturn(Map.of());

    var detail =
        new PendingStartChips(
                new PendingStarts(paths.markerPaths(), new JsonMapper(), new FakeClock()), state)
            .chips()
            .getFirst()
            .detail();

    assertThat(detail)
        .contains("start-1: " + "x".repeat(300) + "\n")
        .contains("start-2: " + "y".repeat(300) + "…");
  }
}
