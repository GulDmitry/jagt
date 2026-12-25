package dev.jagt.orchestrator.job.refine.source;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
  @Tag("scenario:refine/a-source-cannot-be-read")
  void failsOnFileThatCannotBeDecoded() throws IOException {
    Path file = dir.resolve("stops.jsonl");
    Files.write(file, new byte[] {(byte) 0xFF, (byte) 0xFE, '\n'});

    assertThatThrownBy(() -> lines.since(file, 0, _ -> Optional.empty()))
        .isInstanceOf(SourceUnreadable.class);
  }
}
