package dev.jagt.orchestrator.job.codereview.request;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.job.codereview.request.LedgerEntry.Drafted;
import dev.jagt.orchestrator.job.codereview.request.LedgerEntry.Failed;
import dev.jagt.orchestrator.job.codereview.request.LedgerEntry.Posted;
import dev.jagt.orchestrator.job.codereview.request.LedgerEntry.Read;
import dev.jagt.orchestrator.port.codehost.review.AuthorKind;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class RequestLedgerTest {

  private static final String URL = "https://h/a/b/7";

  @Test
  void changeIsReadOnlyWhereReadEntryHoldsItsKey() {
    RequestLedger ledger =
        new RequestLedger(URL, "shop", "", List.of(new Read("h1", Read.Coverage.REVIEWED)));

    assertThat(ledger.read("h1")).isTrue();
    assertThat(ledger.read("h2")).isFalse();
  }

  @Test
  void shipWaitsWhereNoEntryHoldsTheCurrentKey() {
    RequestLedger ledger =
        new RequestLedger(URL, "shop", "", List.of(new Read("h1", Read.Coverage.REVIEWED)));

    assertThat(ledger.shipMayGo("h2", Set.of())).isFalse();
  }

  @Test
  void shipMayGoWhereTheReadFailedForTheCurrentKey() {
    RequestLedger ledger =
        new RequestLedger(URL, "shop", "", List.of(new Failed("h1", "the model timed out")));

    assertThat(ledger.shipMayGo("h1", Set.of())).isTrue();
  }

  @Test
  void shipWaitsWhereDraftIsOwedOnAnOpenThread() {
    RequestLedger ledger =
        new RequestLedger(
            URL,
            "shop",
            "",
            List.of(new Read("h1", Read.Coverage.REVIEWED), new Drafted("T1", AuthorKind.BOT)));

    assertThat(ledger.shipMayGo("h1", Set.of("T1"))).isFalse();
  }

  @Test
  void resolvedThreadOwesNoDraft() {
    RequestLedger ledger =
        new RequestLedger(URL, "shop", "", List.of(new Drafted("T1", AuthorKind.BOT)));

    assertThat(ledger.owed(Set.of())).isEmpty();
    assertThat(ledger.owed(Set.of("T1"))).containsExactly("T1");
  }

  @Test
  void draftAnsweredByNoteIsOwedNoMoreUntilTheThreadIsDraftedAgain() {
    RequestLedger answered =
        new RequestLedger(
            URL, "shop", "", List.of(new Drafted("T1", AuthorKind.BOT), new Posted("T1", "k1")));
    RequestLedger drafted =
        new RequestLedger(
            URL,
            "shop",
            "",
            List.of(
                new Drafted("T1", AuthorKind.BOT),
                new Posted("T1", "k1"),
                new Drafted("T1", AuthorKind.BOT)));

    assertThat(answered.owed(Set.of("T1"))).isEmpty();
    assertThat(drafted.owed(Set.of("T1"))).containsExactly("T1");
  }

  @Test
  void answersAreTheNotesPostedOnTheThread() {
    RequestLedger ledger =
        new RequestLedger(
            URL,
            "shop",
            "",
            List.of(new Posted("T1", "k1"), new Posted("T1", "k2"), new Posted("T2", "k3")));

    assertThat(ledger.answers("T1")).isEqualTo(2);
    assertThat(ledger.posted("k3")).isTrue();
    assertThat(ledger.posted("k4")).isFalse();
  }

  @Test
  void spendAddsUpAndTheCeilingIsReachedAtItsValue() {
    RequestLedger ledger =
        new RequestLedger(
            URL, "shop", "", List.of(new LedgerEntry.Spent(1.0), new LedgerEntry.Spent(1.55)));

    assertThat(ledger.costUsd()).isEqualTo(2.55);
    assertThat(ledger.spentUp(2.55)).isTrue();
    assertThat(ledger.spentUp(2.56)).isFalse();
  }

  @Test
  void countsAreTheLastWordPerNote() {
    RequestLedger ledger =
        new RequestLedger(
            URL,
            "shop",
            "",
            List.of(
                new LedgerEntry.Signalled("5", "0/0/unknown"),
                new LedgerEntry.Signalled("5", "1/0/fixed")));

    assertThat(ledger.counts()).containsOnly(java.util.Map.entry("5", "1/0/fixed"));
  }

  @Test
  void requestEndsOnlyWithAnEndedEntry() {
    RequestLedger open = RequestLedger.of(URL, "shop", "");
    RequestLedger ended =
        new RequestLedger(
            URL, "shop", "", List.of(new LedgerEntry.Ended("merged or closed on the host")));

    assertThat(open.ended()).isFalse();
    assertThat(ended.ended()).isTrue();
  }
}
