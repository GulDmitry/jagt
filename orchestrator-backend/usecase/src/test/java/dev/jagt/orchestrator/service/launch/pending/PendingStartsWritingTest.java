package dev.jagt.orchestrator.service.launch.pending;

import static dev.jagt.orchestrator.service.TestOrchestratorPathsBuilder.orchestratorPaths;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.jagt.orchestrator.task.launch.LaunchRequest;
import dev.jagt.orchestrator.task.launch.PendingStart;
import dev.jagt.orchestrator.task.launch.PendingStart.Placement;
import dev.jagt.orchestrator.task.observe.Writing;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

class PendingStartsWritingTest {

  @Test
  @Tag("scenario:shutdown/a-record-that-cannot-be-read")
  void endingOneStartAnswersUnwrittenWhereTheRecordCannotBeRead(@TempDir Path root)
      throws Exception {
    var paths = orchestratorPaths().withRoot(root).build();
    Files.writeString(paths.markerPaths().pendingStarts(), "{not json");
    var starts = new PendingStarts(paths.markerPaths(), new JsonMapper(), new FakeClock());

    Writing ended = starts.end("ABC-42");

    assertThat(ended).isInstanceOf(Writing.Unwritten.class);
  }

  @Test
  @Tag("scenario:shutdown/a-held-start-comes-to-nothing")
  void aFailedStartAnswersUnwrittenWhereTheRecordCannotBeWritten(@TempDir Path root)
      throws Exception {
    Path blocked = Files.writeString(root.resolve("blocked"), "a file, not a folder");
    var starts =
        new PendingStarts(
            orchestratorPaths().withRoot(blocked).build().markerPaths(),
            new JsonMapper(),
            new FakeClock());
    PendingStart held =
        new PendingStart(
            "ABC-42", LaunchRequest.of("ABC-42"), 0L, Placement.PLACED, "waits for memory", null);

    Writing failed = starts.failed(held, "unknown project shop");

    assertThat(failed).isInstanceOf(Writing.Unwritten.class);
  }

  @Test
  void refusesToBeginOneStartWhereItsRecordCannotBeWritten(@TempDir Path root) throws Exception {
    Path blocked = Files.writeString(root.resolve("blocked"), "a file, not a folder");
    var starts =
        new PendingStarts(
            orchestratorPaths().withRoot(blocked).build().markerPaths(),
            new JsonMapper(),
            new FakeClock());

    assertThatThrownBy(() -> starts.begin("ABC-42", LaunchRequest.of("ABC-42"), Placement.PLACED))
        .isInstanceOf(IllegalStateException.class);
  }

  @Test
  void refusesToHoldOneStartWhereItsRecordCannotBeWritten(@TempDir Path root) throws Exception {
    Path blocked = Files.writeString(root.resolve("blocked"), "a file, not a folder");
    var starts =
        new PendingStarts(
            orchestratorPaths().withRoot(blocked).build().markerPaths(),
            new JsonMapper(),
            new FakeClock());

    assertThatThrownBy(() ->
            starts.waits(
                "ABC-42", LaunchRequest.of("ABC-42"), Placement.PLACED, "waits for memory"))
        .isInstanceOf(IllegalStateException.class);
  }

  @Test
  void endingOneStartTheRecordLacksWritesNothing(@TempDir Path root) throws Exception {
    Path blocked = Files.writeString(root.resolve("blocked"), "a file, not a folder");
    var starts =
        new PendingStarts(
            orchestratorPaths().withRoot(blocked).build().markerPaths(),
            new JsonMapper(),
            new FakeClock());

    Writing ended = starts.end("ABC-42");

    assertThat(ended).isEqualTo(new Writing.Written());
  }

  @Test
  void endingOneStartAnswersWrittenOnceItsRecordIsGone(@TempDir Path root) {
    var starts =
        new PendingStarts(
            orchestratorPaths().withRoot(root).build().markerPaths(),
            new JsonMapper(),
            new FakeClock());
    starts.begin("ABC-42", LaunchRequest.of("ABC-42"), Placement.PLACED);

    Writing ended = starts.end("ABC-42");

    assertThat(ended).isEqualTo(new Writing.Written());
  }
}
