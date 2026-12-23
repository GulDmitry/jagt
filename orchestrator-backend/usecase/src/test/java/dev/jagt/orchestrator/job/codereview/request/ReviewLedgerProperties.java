package dev.jagt.orchestrator.job.codereview.request;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.job.codereview.request.LedgerEntry.Drafted;
import dev.jagt.orchestrator.job.codereview.request.LedgerEntry.Failed;
import dev.jagt.orchestrator.job.codereview.request.LedgerEntry.Posted;
import dev.jagt.orchestrator.job.codereview.request.LedgerEntry.Read;
import dev.jagt.orchestrator.port.codehost.review.AuthorKind;
import dev.jagt.orchestrator.port.host.Layout;
import dev.jagt.orchestrator.port.host.layout.CodeReviewPaths;
import dev.jagt.orchestrator.port.host.layout.RecordPaths;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;

class ReviewLedgerProperties {

  @Property
  void atMostOnePostPerNoteKey(@ForAll("posts") List<Posted> posts) throws IOException {
    Path data = Files.createTempDirectory("review-ledger");
    try {
      Layout layout = new Layout(data, null);
      ReviewLedger ledger = new ReviewLedger(new CodeReviewPaths(layout, new RecordPaths(layout)));
      Subject request = new Subject("shop", "https://h/a/b/7", "", "");

      posts.forEach(post -> ledger.append(request, post));

      List<String> keys =
          ledger.request(request.url()).entries().stream()
              .filter(Posted.class::isInstance)
              .map(entry -> ((Posted) entry).noteKey())
              .toList();
      assertThat(keys).doesNotHaveDuplicates();
    } finally {
      try (Stream<Path> tree = Files.walk(data)) {
        for (Path path : tree.sorted(Comparator.reverseOrder()).toList()) {
          Files.delete(path);
        }
      }
    }
  }

  @Property
  void shipImpliesReadOfCurrentDiffKey(
      @ForAll("entries") List<LedgerEntry> entries,
      @ForAll("diffKeys") String diffKey,
      @ForAll("threads") Set<String> open) {
    RequestLedger ledger = new RequestLedger("u", "shop", "", entries);

    boolean mayShip = ledger.shipMayGo(diffKey, open);

    assertThat(!mayShip || ledger.read(diffKey) || ledger.failed(diffKey)).isTrue();
  }

  @Property
  void resolvedThreadOwesNoDraft(
      @ForAll("entries") List<LedgerEntry> entries, @ForAll("threads") Set<String> open) {
    RequestLedger ledger = new RequestLedger("u", "shop", "", entries);

    assertThat(open).containsAll(ledger.owed(open));
  }

  @Property
  void failedReadIsPaidOncePerDiffKey(
      @ForAll("diffKeys") String diffKey, @ForAll("pollCounts") int polls) {
    RequestLedger ledger = RequestLedger.of("u", "shop", "");
    int paid = 0;
    for (int poll = 0; poll < polls; poll++) {
      if (!ledger.read(diffKey) && !ledger.failed(diffKey)) {
        paid++;
        ledger = ledger.with(new Failed(diffKey, "the model timed out"));
      }
    }

    assertThat(paid).isEqualTo(1);
  }

  @Provide
  Arbitrary<Integer> pollCounts() {
    return Arbitraries.integers().between(1, 20);
  }

  @Provide
  Arbitrary<String> diffKeys() {
    return Arbitraries.of("h1", "h2", "h3");
  }

  @Provide
  Arbitrary<Set<String>> threads() {
    return Arbitraries.of("T1", "T2", "T3").set().ofMaxSize(3);
  }

  @Provide
  Arbitrary<List<Posted>> posts() {
    return Arbitraries.of("T1", "T2")
        .flatMap(thread -> Arbitraries.of("k1", "k2", "k3").map(key -> new Posted(thread, key)))
        .list()
        .ofMaxSize(12);
  }

  @Provide
  Arbitrary<List<LedgerEntry>> entries() {
    Arbitrary<LedgerEntry> read = diffKeys().map(key -> new Read(key, Read.Coverage.REVIEWED));
    Arbitrary<LedgerEntry> failed = diffKeys().map(key -> new Failed(key, "no model"));
    Arbitrary<LedgerEntry> drafted =
        Arbitraries.of("T1", "T2", "T3").map(thread -> new Drafted(thread, AuthorKind.BOT));
    Arbitrary<LedgerEntry> posted =
        Arbitraries.of("T1", "T2", "T3").map(thread -> new Posted(thread, "k-" + thread));
    return Arbitraries.oneOf(read, failed, drafted, posted).list().ofMaxSize(10);
  }
}
