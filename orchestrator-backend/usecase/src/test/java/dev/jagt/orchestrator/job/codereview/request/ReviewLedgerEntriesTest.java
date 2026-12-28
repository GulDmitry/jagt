package dev.jagt.orchestrator.job.codereview.request;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.job.codereview.request.LedgerEntry.Read;
import dev.jagt.orchestrator.port.host.Layout;
import dev.jagt.orchestrator.port.host.layout.CodeReviewPaths;
import dev.jagt.orchestrator.port.host.layout.RecordPaths;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReviewLedgerEntriesTest {

  @TempDir private Path data;

  private final Subject request = new Subject("shop", "https://h/a/b/7", "git@h:a/b.git", "");

  private CodeReviewPaths paths;

  @BeforeEach
  void pathsUnderTheTempDir() {
    Layout layout = new Layout(data, null);
    paths = new CodeReviewPaths(layout, new RecordPaths(layout));
  }

  @Tag("scenario:code-review/the-entries-are-the-only-store")
  @Test
  void requestOfTheOldFormatIsTheRowOfItsOwnUrl() throws IOException {
    Files.createDirectories(data.resolve("jagt"));
    Files.writeString(
        data.resolve("jagt/code-review.json"),
        """
        [{"url":"https://h/a/b/1","project":"shop","taskId":"","heads":["aaa1111"],"keys":[],
          "signals":{"answers":{},"counts":{},"costUsd":0},"ended":false},
         {"url":"https://h/a/b/7","project":"shop","taskId":"","heads":["bbb2222"],"keys":[],
          "signals":{"answers":{},"counts":{},"costUsd":0},"ended":true}]
        """);

    RequestLedger read = new ReviewLedger(paths).request(request.url());

    assertThat(read.heads()).containsExactly("bbb2222");
    assertThat(read.ended()).isTrue();
  }

  @Tag("scenario:code-review/the-entries-are-the-only-store")
  @Test
  void rowOfTheOldFormatWithNoSpendKeepsNoSpentEntryWhereItNeverEnded() throws IOException {
    Files.createDirectories(data.resolve("jagt"));
    Files.writeString(
        data.resolve("jagt/code-review.json"),
        """
        [{"url":"https://h/a/b/7","project":"shop","taskId":"","heads":[],"keys":[],
          "signals":{"answers":{},"counts":{},"costUsd":0},"ended":false}]
        """);

    RequestLedger read = new ReviewLedger(paths).request(request.url());

    assertThat(read.entries()).noneMatch(LedgerEntry.Spent.class::isInstance);
    assertThat(read.ended()).isFalse();
  }

  @Tag("scenario:code-review/the-entries-are-the-only-store")
  @Test
  void appendsNewNoteKeyAndAnswersTrueWhereOpeningIsAlreadyHeld() {
    ReviewLedger ledger = new ReviewLedger(paths);

    boolean posted = ledger.append(request, new LedgerEntry.Posted("t1", "k1"));
    boolean opened = ledger.append(request, new LedgerEntry.Opened(request.url(), "shop", ""));

    assertThat(posted).isTrue();
    assertThat(opened).isTrue();
    assertThat(ledger.request(request.url()).posted("k1")).isTrue();
  }

  @Tag("scenario:code-review/the-entries-are-the-only-store")
  @Test
  void fileOfOtherKindInTheLedgersFolderIsNoRequest() throws IOException {
    ReviewLedger ledger = new ReviewLedger(paths);
    ledger.append(request, new Read("0123abc", Read.Coverage.REVIEWED));
    try (Stream<Path> kept = Files.list(paths.ledgers())) {
      Files.copy(kept.findFirst().orElseThrow(), paths.ledgers().resolve("copy.txt"));
    }

    assertThat(ledger.requests()).extracting(RequestLedger::url).containsExactly(request.url());
  }
}
