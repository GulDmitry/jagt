package dev.jagt.orchestrator.job.codereview.request;

import static dev.jagt.orchestrator.testing.TestUnreadBuilder.unread;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.codereview.request.LedgerEntry.Drafted;
import dev.jagt.orchestrator.job.codereview.request.LedgerEntry.Ended;
import dev.jagt.orchestrator.job.codereview.request.LedgerEntry.Read;
import dev.jagt.orchestrator.port.codehost.review.AuthorKind;
import dev.jagt.orchestrator.port.codehost.review.RequestNote;
import dev.jagt.orchestrator.port.codehost.review.RequestNotes;
import dev.jagt.orchestrator.port.codehost.review.Resolution;
import dev.jagt.orchestrator.port.host.Layout;
import dev.jagt.orchestrator.port.host.layout.CodeReviewPaths;
import dev.jagt.orchestrator.port.host.layout.RecordPaths;
import dev.jagt.orchestrator.task.observe.Billed;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class LedgerShipReadinessTest {

  private static final String URL = "https://h/a/b/7";

  @TempDir private Path data;

  private final RequestNotes notes = mock(RequestNotes.class);

  private final Subject tree =
      new Subject("shop", RequestLedger.treeKey("ABC-42"), "git@h:a/b.git", "ABC-42");
  private final Subject request = new Subject("shop", URL, "git@h:a/b.git", "ABC-42");

  private ReviewLedger ledger;
  private LedgerShipReadiness readiness;

  @BeforeEach
  void readinessOverLedgersUnderTheTempDir() {
    Layout layout = new Layout(data, null);
    ledger = new ReviewLedger(new CodeReviewPaths(layout, new RecordPaths(layout)));
    readiness = new LedgerShipReadiness(ledger, notes);
  }

  @Test
  void shipWaitsWhereNoReadHoldsTheCurrentKey() {
    ledger.append(tree, new Read("h1", Read.Coverage.REVIEWED));

    assertThat(readiness.mayShip("ABC-42", "h2")).isFalse();
  }

  @Test
  void shipWaitsWhereTheTaskHoldsNoLedgerOfItsOwnChange() {
    ledger.append(tree, new Read("h1", Read.Coverage.REVIEWED));

    assertThat(readiness.mayShip("ABC-43", "h1")).isFalse();
  }

  @Test
  void shipGoesWhereTheCurrentKeyWasReadAndNoDraftIsOwed() {
    ledger.append(tree, new Read("h1", Read.Coverage.REVIEWED));

    assertThat(readiness.mayShip("ABC-42", "h1")).isTrue();
  }

  @ParameterizedTest
  @CsvSource({
    "ABC-42, OPEN, false, false",
    "ABC-42, RESOLVED, false, true",
    "ABC-42, OPEN, true, true",
    "ABC-43, OPEN, false, true"
  })
  void shipFollowsTheDraftOwedOnTheThreadsTheHostShows(
      String holder, Resolution resolution, boolean ended, boolean mayShip) {
    ledger.append(tree, new Read("h1", Read.Coverage.REVIEWED));
    Subject owing = new Subject("shop", URL, "git@h:a/b.git", holder);
    ledger.append(owing, new Drafted("T1", AuthorKind.BOT));
    if (ended) {
      ledger.append(owing, new Ended("merged"));
    }
    RequestNote note = RequestNote.defaults().withThread("T1").withResolution(resolution);
    when(notes.notes("shop", URL)).thenReturn(Billed.read(List.of(note), TokenUsage.NONE));

    assertThat(readiness.mayShip("ABC-42", "h1")).isEqualTo(mayShip);
  }

  @Test
  void shipGoesWhereTheHostCannotListTheNotesOfAnOwingRequest() {
    ledger.append(tree, new Read("h1", Read.Coverage.REVIEWED));
    ledger.append(request, new Drafted("T1", AuthorKind.BOT));
    when(notes.notes("shop", URL)).thenReturn(unread().withFailure("rate limited").build());

    assertThat(readiness.mayShip("ABC-42", "h1")).isTrue();
  }
}
