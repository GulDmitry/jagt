package dev.jagt.orchestrator.job.codereview.request;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.host.Layout;
import dev.jagt.orchestrator.port.host.layout.CodeReviewPaths;
import dev.jagt.orchestrator.port.host.layout.RecordPaths;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReviewLedgerCorruptEntriesTest {

  @TempDir private Path data;

  @Test
  void entriesFileThatCannotBeParsedMovesAsideAndTheRequestStartsEmpty() throws IOException {
    Layout layout = new Layout(data, null);
    CodeReviewPaths paths = new CodeReviewPaths(layout, new RecordPaths(layout));
    String url = "https://h/a/b/7";
    Path file = paths.ledgers().resolve(Digests.of(url) + ".jsonl");
    Files.createDirectories(file.getParent());
    Files.writeString(file, "{not json\n");

    RequestLedger request = new ReviewLedger(paths).request(url);

    assertThat(request.entries()).isEmpty();
    assertThat(file).doesNotExist();
    assertThat(file.resolveSibling(file.getFileName() + ".corrupt")).exists();
  }
}
