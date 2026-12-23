package dev.jagt.orchestrator.job.codereview.request;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.job.codereview.request.LedgerEntry.Read;
import dev.jagt.orchestrator.port.host.Layout;
import dev.jagt.orchestrator.port.host.layout.CodeReviewPaths;
import dev.jagt.orchestrator.port.host.layout.RecordPaths;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReviewLedgerTest {

  private static final String OLD_ROWS =
      """
      [{"url":"https://h/a/b/7","project":"shop","taskId":"",
        "heads":["0123abc"],"keys":["k1"],
        "signals":{"answers":{"T1":2},"counts":{"5":"1/0/fixed"},"costUsd":1.25},
        "ended":false}]
      """;

  @TempDir private Path data;

  private final Subject request = new Subject("shop", "https://h/a/b/7", "git@h:a/b.git", "");

  private CodeReviewPaths paths;

  @BeforeEach
  void pathsUnderTheTempDir() {
    Layout layout = new Layout(data, null);
    paths = new CodeReviewPaths(layout, new RecordPaths(layout));
  }

  @Test
  void ledgerThatCannotBeParsedMovesAsideAndStartsEmpty() throws IOException {
    Path file = data.resolve("jagt/code-review.json");
    Files.createDirectories(file.getParent());
    Files.writeString(file, "{not json");

    assertThat(new ReviewLedger(paths).requests()).isEmpty();

    assertThat(data.resolve("jagt/code-review.json.corrupt")).exists();
    assertThat(file).doesNotExist();
  }

  @Test
  void entriesSurviveNewLedgerReadingTheSameFiles() {
    new ReviewLedger(paths).append(request, new Read("0123abc", Read.Coverage.REVIEWED));
    new ReviewLedger(paths).append(request, new LedgerEntry.Spent(1.25));
    new ReviewLedger(paths).append(request, new LedgerEntry.Signalled("5", "1/0/fixed"));

    RequestLedger read = new ReviewLedger(paths).request(request.url());

    assertThat(read.heads()).containsExactly("0123abc");
    assertThat(read.costUsd()).isEqualTo(1.25);
    assertThat(read.counts()).containsEntry("5", "1/0/fixed");
    assertThat(read.project()).isEqualTo("shop");
  }

  @Test
  void noteKeyTheLedgerHoldsIsRefusedAndNothingIsWritten() {
    ReviewLedger ledger = new ReviewLedger(paths);
    ledger.append(request, new LedgerEntry.Posted("t1", "k1"));

    boolean appended = ledger.append(request, new LedgerEntry.Posted("t2", "k1"));

    assertThat(appended).isFalse();
    assertThat(ledger.request(request.url()).answers("t2")).isZero();
  }

  @Test
  void openingARequestAlreadyHeldAddsNoEntry() {
    ReviewLedger ledger = new ReviewLedger(paths);
    ledger.append(request, new LedgerEntry.Opened(request.url(), "shop", ""));
    ledger.append(request, new LedgerEntry.Opened(request.url(), "shop", ""));

    assertThat(ledger.request(request.url()).entries()).hasSize(1);
  }

  @Test
  void rowsOfTheOldFormatReadAsHeadsAndKeysAndSignals() throws IOException {
    Files.createDirectories(data.resolve("jagt"));
    Files.writeString(data.resolve("jagt/code-review.json"), OLD_ROWS);

    RequestLedger read = new ReviewLedger(paths).request(request.url());

    assertThat(read.heads()).containsExactly("0123abc");
    assertThat(read.posted("k1")).isTrue();
    assertThat(read.answers("T1")).isEqualTo(2);
    assertThat(read.counts()).containsEntry("5", "1/0/fixed");
    assertThat(read.costUsd()).isEqualTo(1.25);
    assertThat(new ReviewLedger(paths).requests())
        .extracting(RequestLedger::url)
        .containsExactly(request.url());
  }

  @Test
  void appendingToARequestOfTheOldFormatKeepsWhatItHeld() throws IOException {
    Files.createDirectories(data.resolve("jagt"));
    Files.writeString(data.resolve("jagt/code-review.json"), OLD_ROWS);
    ReviewLedger ledger = new ReviewLedger(paths);

    ledger.append(request, new Read("fedcba9", Read.Coverage.REVIEWED));

    assertThat(new ReviewLedger(paths).request(request.url()).heads())
        .containsExactly("0123abc", "fedcba9");
    assertThat(new ReviewLedger(paths).requests()).hasSize(1);
  }

  @Test
  void taskMayShipOnlyWhenItsChangeWasRead() {
    ReviewLedger ledger = new ReviewLedger(paths);
    Subject tree = new Subject("shop", RequestLedger.treeKey("ABC-42"), "", "ABC-42");
    ledger.append(tree, new Read("t1", Read.Coverage.REVIEWED));

    assertThat(ledger.mayShip("ABC-42", "t1")).isTrue();
    assertThat(ledger.mayShip("ABC-42", "t2")).isFalse();
    assertThat(ledger.mayShip("ABC-43", "t1")).isFalse();
  }
}
