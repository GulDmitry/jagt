package dev.jagt.orchestrator.adapter.replay;

import static dev.jagt.orchestrator.adapter.replay.TestRecordingBuilder.recording;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ch.qos.logback.classic.spi.ILoggingEvent;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RecordingTest {

  @Test
  void readsBackTheLinesWriteRecorded(@TempDir Path root) {
    Path file = root.resolve("recording.jsonl");
    List<RecordingLine> lines =
        List.of(
            new RecordingLine.Opened("ABC-1", 1, "ship"),
            new RecordingLine.Wrote("ABC-1", 1, Map.of("a.txt", "done")));

    Recording.write(file, lines);

    assertThat(Recording.read(file)).isEqualTo(lines);
  }

  @Test
  void startsReplayingAsNotDivergedAndIsDivergedOnceAnythingDiverges(@TempDir Path root)
      throws Exception {
    Path file = root.resolve("recording.jsonl");
    Files.writeString(file, "\n");
    Recording recording = recording().withFile(file).build();

    boolean before = recording.diverged();
    recording.diverge("ABC-1", "ship", "the turn never opened");

    assertThat(before).isFalse();
    assertThat(recording.diverged()).isTrue();
  }

  @Test
  void logsOnlyTheFirstDivergenceBecauseLaterOneFollowsFromIt(@TempDir Path root) throws Exception {
    Path file = root.resolve("recording.jsonl");
    Files.writeString(file, "\n");
    Recording recording = recording().withFile(file).build();
    try (FakeLogCapture log = new FakeLogCapture(Recording.class)) {
      recording.diverge("ABC-1", "ship", "first cause");
      recording.diverge("ABC-1", "deploy", "second cause");

      assertThat(log.events()).hasSize(1);
      assertThat(log.events().getFirst().getKeyValuePairs())
          .anyMatch(pair -> "cause".equals(pair.key) && "first cause".equals(pair.value));
    }
  }

  @Test
  void saysOnlyOnceThatTheReplayDrainedHoweverOftenItIsToldSo(@TempDir Path root) throws Exception {
    Path file = root.resolve("recording.jsonl");
    Files.writeString(file, "\n");
    Recording recording = recording().withFile(file).build();
    try (FakeLogCapture log = new FakeLogCapture(Recording.class)) {
      recording.drain();
      List<String> afterFirst =
          log.events().stream().map(ILoggingEvent::getFormattedMessage).toList();
      recording.drain();

      assertThat(afterFirst).containsExactly("replay drained");
      assertThat(log.events()).hasSize(1);
      assertThat(recording.drained()).isTrue();
    }
  }

  @Test
  void neverSaysTheReplayDrainedOnceItDiverged(@TempDir Path root) throws Exception {
    Path file = root.resolve("recording.jsonl");
    Files.writeString(file, "\n");
    Recording recording = recording().withFile(file).build();
    recording.diverge("ABC-1", "ship", "the turn never opened");
    try (FakeLogCapture log = new FakeLogCapture(Recording.class)) {
      recording.drain();

      assertThat(log.events()).isEmpty();
      assertThat(recording.drained()).isFalse();
    }
  }

  @Tag("scenario:config-keys/a-replay-without-a-recording-is-refused")
  @Test
  void refusesToStartWhenNoRecordingIsNamed() {
    assertThatThrownBy(() -> new Recording(new Recording.Source(null)))
        .isInstanceOf(IllegalStateException.class);
  }
}
