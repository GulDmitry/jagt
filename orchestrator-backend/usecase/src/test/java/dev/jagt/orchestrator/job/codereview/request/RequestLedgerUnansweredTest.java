package dev.jagt.orchestrator.job.codereview.request;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.job.codereview.request.LedgerEntry.Drafted;
import dev.jagt.orchestrator.job.codereview.request.LedgerEntry.Posted;
import dev.jagt.orchestrator.port.codehost.review.AuthorKind;
import java.util.List;
import org.junit.jupiter.api.Test;

class RequestLedgerUnansweredTest {

  @Test
  void unansweredAreTheDraftedThreadsNoNoteAnsweredWhateverTheHostShows() {
    RequestLedger ledger =
        new RequestLedger(
            "https://h/a/b/7",
            "shop",
            "",
            List.of(
                new Drafted("T1", AuthorKind.BOT),
                new Drafted("T2", AuthorKind.BOT),
                new Posted("T2", "k1")));

    assertThat(ledger.unanswered()).containsExactly("T1");
  }
}
