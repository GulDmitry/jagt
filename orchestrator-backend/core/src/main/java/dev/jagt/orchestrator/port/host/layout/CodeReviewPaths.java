package dev.jagt.orchestrator.port.host.layout;

import dev.jagt.orchestrator.port.host.Layout;
import java.nio.file.Path;
import lombok.RequiredArgsConstructor;

/**
 * What the code reviewer keeps: its ledger (one file per request), its checkouts and its
 * statistics.
 */
@RequiredArgsConstructor
public class CodeReviewPaths {

  private final Layout layout;
  private final RecordPaths records;

  public Path ledger() {
    return layout.data().resolve("jagt").resolve("code-review.json");
  }

  public Path ledgers() {
    return layout.data().resolve("jagt").resolve("code-review").resolve("ledgers");
  }

  public Path checkouts() {
    return layout.data().resolve("jagt").resolve("code-review").resolve("checkouts");
  }

  public Path stats() {
    return records.record("code-review.jsonl");
  }
}
