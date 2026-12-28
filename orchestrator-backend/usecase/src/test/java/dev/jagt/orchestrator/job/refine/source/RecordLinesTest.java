package dev.jagt.orchestrator.job.refine.source;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ch.qos.logback.classic.spi.ILoggingEvent;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

class RecordLinesTest {

  @TempDir private Path dir;

  private final RecordLines lines = new RecordLines(new JsonMapper());

  @Test
  void readsOnlyLinesAfterTheCursorOldestFirst() throws IOException {
    Path file = dir.resolve("stops.jsonl");
    Files.writeString(
        file,
        """
        {"at":300,"task":"ABC-43","trigger":"c"}
        {"at":100,"task":"ABC-41","trigger":"a"}
        {"at":200,"task":"ABC-42","trigger":"b"}
        """);

    List<RefineItem> read =
        lines.since(
            file,
            100,
            line ->
                Optional.of(
                    new RefineItem(
                        "stops",
                        line.path("at").asLong(0),
                        line.path("task").asString(""),
                        line.path("trigger").asString(""),
                        "")));

    assertThat(read)
        .containsExactly(
            new RefineItem("stops", 200, "ABC-42", "b", ""),
            new RefineItem("stops", 300, "ABC-43", "c", ""));
  }

  @Test
  void skipsLinesTheSourceTakesNoItemFrom() throws IOException {
    Path file = dir.resolve("stops.jsonl");
    Files.writeString(file, "{\"at\":200}\n");

    assertThat(lines.since(file, 0, _ -> Optional.empty())).isEmpty();
  }

  @Test
  void readsNothingWhenTheFileDoesNotExist() {
    assertThat(lines.since(dir.resolve("none.jsonl"), 0, _ -> Optional.empty())).isEmpty();
  }

  @Test
  @Tag("scenario:refine/a-malformed-line-is-skipped")
  void skipsLineThatIsNotJsonAndReadsTheOthers() throws IOException {
    Path file = dir.resolve("stops.jsonl");
    Files.writeString(file, "{\"at\":100}\nnot json\n{\"at\":200}\n");

    List<RefineItem> read =
        lines.since(
            file,
            0,
            line -> Optional.of(new RefineItem("stops", line.path("at").asLong(0), "", "", "")));

    assertThat(read)
        .containsExactly(
            new RefineItem("stops", 100, "", "", ""), new RefineItem("stops", 200, "", "", ""));
  }

  @Test
  @Tag("scenario:refine/a-malformed-line-is-skipped")
  void warnsOnceWithTheCountOfLinesNotJson() throws IOException {
    Path file = dir.resolve("stops.jsonl");
    Files.writeString(file, "{\"at\":100}\nnot json\n{\"at\":200}\nalso not json\n");

    try (FakeLogCapture log = new FakeLogCapture(RecordLines.class)) {
      lines.since(file, 0, _ -> Optional.empty());

      assertThat(log.events())
          .filteredOn(event -> "record lines skipped".equals(event.getMessage()))
          .singleElement()
          .extracting(ILoggingEvent::getKeyValuePairs)
          .satisfies(pairs ->
              assertThat(pairs)
                  .extracting(pair -> pair.key + "=" + pair.value)
                  .contains("value=2"));
    }
  }

  @Test
  @Tag("scenario:refine/a-malformed-line-is-skipped")
  void warnsOfNoSkippedLinesWhereEveryLineIsJson() throws IOException {
    Path file = dir.resolve("stops.jsonl");
    Files.writeString(file, "{\"at\":100}\n{\"at\":200}\n");

    try (FakeLogCapture log = new FakeLogCapture(RecordLines.class)) {
      lines.since(file, 0, _ -> Optional.empty());

      assertThat(log.events())
          .noneMatch(event -> "record lines skipped".equals(event.getMessage()));
    }
  }

  @Test
  @Tag("scenario:refine/a-source-cannot-be-read")
  void failsOnFileThatCannotBeDecoded() throws IOException {
    Path file = dir.resolve("stops.jsonl");
    Files.write(file, new byte[] {(byte) 0xFF, (byte) 0xFE, '\n'});

    assertThatThrownBy(() -> lines.since(file, 0, _ -> Optional.empty()))
        .isInstanceOf(SourceUnreadable.class);
  }
}
