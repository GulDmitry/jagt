package dev.jagt.orchestrator.job.codereview.signals;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.jagt.orchestrator.port.host.Layout;
import dev.jagt.orchestrator.port.host.layout.CodeReviewPaths;
import dev.jagt.orchestrator.port.host.layout.RecordPaths;
import dev.jagt.orchestrator.testing.FakeClock;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReviewStatsTest {

  @TempDir private Path data;

  @Test
  void appendWritesOneDatedLineOfTheRatingToTheRecord() throws IOException {
    Layout layout = new Layout(data, null);
    CodeReviewPaths paths = new CodeReviewPaths(layout, new RecordPaths(layout));
    FakeClock clock = new FakeClock();

    new ReviewStats(paths, clock)
        .append(
            "https://h/a/b/7",
            "21",
            ReviewStats.NOTE,
            new ReviewStats.Rating(2, 1, "fixed", "unknown"),
            "digest");

    assertThat(Files.readAllLines(paths.stats()))
        .singleElement()
        .satisfies(line ->
            assertThat(line)
                .contains("\"at\":\"2026-10-23T10:00:00Z\"", "\"request\":\"https://h/a/b/7\"")
                .contains("\"note\":\"21\"", "\"kind\":\"note\"", "\"likes\":2")
                .contains("\"dislikes\":1", "\"brief\":\"digest\""));
  }

  @Test
  void appendFailsWhereTheRecordCannotBeWritten() throws IOException {
    Layout layout = new Layout(data, null);
    CodeReviewPaths paths = new CodeReviewPaths(layout, new RecordPaths(layout));
    Files.createDirectories(paths.stats());
    ReviewStats stats = new ReviewStats(paths, new FakeClock());

    assertThatThrownBy(() ->
            stats.append(
                "https://h/a/b/7",
                "21",
                ReviewStats.NOTE,
                new ReviewStats.Rating(2, 1, "fixed", "unknown"),
                "digest"))
        .isInstanceOf(UncheckedIOException.class);
  }
}
