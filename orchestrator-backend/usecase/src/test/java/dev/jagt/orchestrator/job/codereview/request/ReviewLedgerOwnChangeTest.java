package dev.jagt.orchestrator.job.codereview.request;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.job.codereview.request.LedgerEntry.Read;
import dev.jagt.orchestrator.port.host.Layout;
import dev.jagt.orchestrator.port.host.layout.CodeReviewPaths;
import dev.jagt.orchestrator.port.host.layout.RecordPaths;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReviewLedgerOwnChangeTest {

  @TempDir private Path data;

  private final Subject ownChange =
      new Subject("shop", RequestLedger.treeKey("ABC-42"), "git@h:a/b.git", "ABC-42");

  private final Subject request = new Subject("shop", "https://h/a/b/7", "git@h:a/b.git", "ABC-42");

  private CodeReviewPaths paths;

  @BeforeEach
  void pathsUnderTheTempDir() {
    Layout layout = new Layout(data, null);
    paths = new CodeReviewPaths(layout, new RecordPaths(layout));
  }

  @Test
  @Tag("scenario:code-review/a-task-s-own-change-is-no-request")
  void ownChangeLedgerIsNoRequest() {
    ReviewLedger ledger = new ReviewLedger(paths);
    ledger.append(ownChange, new Read("0123abc", Read.Coverage.REVIEWED));
    ledger.append(request, new Read("fedcba9", Read.Coverage.REVIEWED));

    assertThat(ledger.requests()).extracting(RequestLedger::url).containsExactly(request.url());
  }

  @Test
  void ownChangeLedgerStaysReadableByItsKey() {
    ReviewLedger ledger = new ReviewLedger(paths);
    ledger.append(ownChange, new Read("0123abc", Read.Coverage.REVIEWED));

    assertThat(ledger.request(ownChange.url()).heads()).containsExactly("0123abc");
  }
}
