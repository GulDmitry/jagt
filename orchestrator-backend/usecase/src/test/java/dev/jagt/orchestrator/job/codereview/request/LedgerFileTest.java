package dev.jagt.orchestrator.job.codereview.request;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LedgerFileTest {

  @Test
  void appendFailsWhereTheLedgerCannotBeWritten(@TempDir Path root) throws Exception {
    Path ledger = Files.createDirectories(root.resolve("ledger.jsonl"));
    List<LedgerEntry> lines = List.of(new LedgerEntry.Opened("https://host/r/42", "web", "ABC-42"));

    assertThatThrownBy(() -> LedgerFile.append(ledger, lines))
        .isInstanceOf(UncheckedIOException.class);
  }
}
