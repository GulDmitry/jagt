package dev.jagt.orchestrator.job.codereview.request;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.host.Layout;
import dev.jagt.orchestrator.port.host.layout.CodeReviewPaths;
import dev.jagt.orchestrator.port.host.layout.RecordPaths;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReviewLedgerTest {

  @TempDir private Path data;

  @Test
  void ledgerThatCannotBeParsedMovesAsideAndStartsEmpty() throws IOException {
    Path file = data.resolve("jagt/code-review.json");
    Files.createDirectories(file.getParent());
    Layout layout = new Layout(data, null);
    CodeReviewPaths paths = new CodeReviewPaths(layout, new RecordPaths(layout));
    Files.writeString(file, "{not json");

    List<LedgerRow> rows = new ReviewLedger(paths).rows();

    assertThat(rows).isEmpty();
    assertThat(data.resolve("jagt/code-review.json.corrupt")).exists();
    assertThat(file).doesNotExist();
  }

  @Test
  void rowSurvivesNewLedgerReadingTheSameFile() {
    Layout layout = new Layout(data, null);
    CodeReviewPaths paths = new CodeReviewPaths(layout, new RecordPaths(layout));
    new ReviewLedger(paths)
        .update("https://h/a/b/7", "shop", "", row -> row.withHeads(List.of("0123abc")));

    LedgerRow read = new ReviewLedger(paths).row("https://h/a/b/7").orElseThrow();

    assertThat(read.heads()).containsExactly("0123abc");
  }

  @Test
  void spendAnswersAndCountsSurviveNewLedgerReadingTheSameFile() {
    Layout layout = new Layout(data, null);
    CodeReviewPaths paths = new CodeReviewPaths(layout, new RecordPaths(layout));
    new ReviewLedger(paths)
        .update(
            "https://h/a/b/7",
            "shop",
            "",
            row ->
                row.withCostUsd(1.25)
                    .withAnswers(Map.of("T1", 2))
                    .withCounts(Map.of("5", "1/0/fixed")));

    LedgerRow read = new ReviewLedger(paths).row("https://h/a/b/7").orElseThrow();

    assertThat(read.signals().costUsd()).isEqualTo(1.25);
    assertThat(read.answers()).containsEntry("T1", 2);
    assertThat(read.counts()).containsEntry("5", "1/0/fixed");
  }
}
