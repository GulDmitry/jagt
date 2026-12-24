package dev.jagt.orchestrator.job.refine.source;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.host.Layout;
import dev.jagt.orchestrator.port.host.layout.CodeReviewPaths;
import dev.jagt.orchestrator.port.host.layout.RecordPaths;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

class ReviewNotesSourceTest {

  @TempDir private Path data;

  @Test
  @Tag("scenario:refine/review-notes-are-recorded")
  void collectsOnlyNotesRatedDownNamingTheirReason() throws IOException {
    Files.createDirectories(data.resolve("records"));
    Files.writeString(
        data.resolve("records/code-review.jsonl"),
        """
        {"at":"1970-01-01T00:00:00.100Z","request":"r1","note":"n1","kind":"note","likes":0,"dislikes":1,"resolution":"unknown","reason":"wrong file","brief":"b"}
        {"at":"1970-01-01T00:00:00.200Z","request":"r2","note":"n2","kind":"note","likes":1,"dislikes":0,"resolution":"fixed","reason":"","brief":"b"}
        {"at":"1970-01-01T00:00:00.300Z","request":"r3","note":"n3","kind":"reply","likes":0,"dislikes":2,"resolution":"unknown","reason":"","brief":""}
        """);
    Layout layout = new Layout(data, null);
    ReviewNotesSource source =
        new ReviewNotesSource(
            new RecordLines(new JsonMapper()),
            new CodeReviewPaths(layout, new RecordPaths(layout)));

    List<RefineItem> read = source.since(0);

    assertThat(read)
        .containsExactly(
            new RefineItem("review-notes", 100, "r1", "wrong file", ""),
            new RefineItem("review-notes", 300, "r3", "unknown", ""));
  }

  @Test
  @Tag("scenario:refine/unfixed-findings-are-recorded")
  void collectsOnlyNotesTheSessionDidNotFix() throws IOException {
    Files.createDirectories(data.resolve("records"));
    Files.writeString(
        data.resolve("records/code-review.jsonl"),
        """
        {"at":"1970-01-01T00:00:00.100Z","request":"r1","note":"n1","kind":"note","likes":0,"dislikes":0,"resolution":"no-change","reason":"","brief":"b"}
        {"at":"1970-01-01T00:00:00.200Z","request":"r2","note":"n2","kind":"note","likes":0,"dislikes":0,"resolution":"fixed","reason":"","brief":"b"}
        {"at":"1970-01-01T00:00:00.300Z","request":"r3","note":"n3","kind":"note","likes":0,"dislikes":0,"resolution":"question","reason":"","brief":"b"}
        {"at":"1970-01-01T00:00:00.400Z","request":"r4","note":"n4","kind":"reply","likes":0,"dislikes":0,"resolution":"no-change","reason":"","brief":""}
        {"at":"1970-01-01T00:00:00.500Z","request":"r5","note":"n5","kind":"note","likes":0,"dislikes":0,"resolution":"unknown","reason":"","brief":"b"}
        """);
    Layout layout = new Layout(data, null);
    ReviewNotesSource source =
        new ReviewNotesSource(
            new RecordLines(new JsonMapper()),
            new CodeReviewPaths(layout, new RecordPaths(layout)));

    List<RefineItem> read = source.since(0);

    assertThat(read)
        .containsExactly(
            new RefineItem("review-notes", 100, "r1", "not fixed, no-change", ""),
            new RefineItem("review-notes", 300, "r3", "not fixed, question", ""));
  }
}
