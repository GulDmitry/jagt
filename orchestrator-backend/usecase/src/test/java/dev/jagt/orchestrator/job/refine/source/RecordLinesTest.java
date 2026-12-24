package dev.jagt.orchestrator.job.refine.source;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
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
  void failsOnLineThatIsNotJson() throws IOException {
    Path file = dir.resolve("stops.jsonl");
    Files.writeString(file, "{\"at\":1}\nnot json\n");

    assertThatThrownBy(() -> lines.since(file, 0, _ -> Optional.empty()))
        .isInstanceOf(SourceUnreadable.class);
  }
}
