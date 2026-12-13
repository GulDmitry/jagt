package dev.jagt.orchestrator.job.codereview.signals;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.codereview.request.LedgerRow;
import dev.jagt.orchestrator.job.codereview.request.Subject;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.review.AuthorKind;
import dev.jagt.orchestrator.port.codehost.review.Reaction;
import dev.jagt.orchestrator.port.codehost.review.RequestNote;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ReviewSignalsJobRatingTest {

  private final SignalRecorder recorder = mock(SignalRecorder.class);
  private final ReviewSignalsWorldModel world = ReviewSignalsWorldModel.of(recorder);

  @ParameterizedTest
  @CsvSource({
    "'AI review note: react with a thumbs up if it helps, a thumbs down if it does not.', 1",
    "'AI note: 👍 helps, 👎 does not; reply with what is wrong.', 1",
    "'AI <!-- jagt-review:k1 -->', 1",
    "'looks good to me', 0"
  })
  void ratesOnlyWhatJagtPostedOnListedRequestNoRowKnowsYet(String body, int rated) {
    Subject subject = new Subject("shop", "https://h/a/b/9", "r", "t1");
    world.ledgerHolds();
    world.listsSubjects(subject);
    world.notesAre(
        subject.url(),
        new Answer<>(
            Optional.of(
                List.of(
                    RequestNote.defaults().withId("8").withKind(AuthorKind.ACTOR).withBody(body))),
            TokenUsage.NONE));
    when(world.notes().reactions(anyString(), anyString(), anyList()))
        .thenReturn(new Answer<>(Optional.of(Map.of()), TokenUsage.NONE));

    world.job().run();

    verify(world.notes(), times(rated)).reactions("shop", subject.url(), List.of("8"));
  }

  @Test
  void humanReplyUnderOurNoteIsReadWithItsReactionsAndHandedToTheRecorder() {
    RequestNote threaded = world.ours().withThread("th1");
    RequestNote reply =
        RequestNote.defaults().withId("6").withThread("th1").withBody("the lock is held");
    RequestNote stranger =
        RequestNote.defaults().withId("7").withThread("th9").withBody("unrelated");
    when(world.ledger().rows()).thenReturn(List.of(world.row()));
    world.listsNothing();
    world.notesAre(
        world.row().url(),
        new Answer<>(Optional.of(List.of(threaded, reply, stranger)), TokenUsage.NONE));
    Answer<Map<String, Reaction>> none = new Answer<>(Optional.of(Map.of()), TokenUsage.NONE);
    when(world.notes().reactions(anyString(), anyString(), anyList())).thenReturn(none);

    world.job().run();

    verify(world.notes()).reactions("shop", world.row().url(), List.of("5", "6"));
    verify(recorder).record(world.row(), Map.of("5", threaded), Map.of("6", reply), Map.of());
  }

  @ParameterizedTest
  @CsvSource({"'', 0", "t1, 1"})
  void readsAndKeepsRowOnlyForRequestsHeldByTasks(String taskId, int reads) {
    Subject subject = new Subject("shop", "https://h/a/b/9", "r", taskId);
    world.ledgerHolds();
    world.listsSubjects(subject);
    world.notesAre(subject.url(), world.noNotes());

    world.job().run();

    verify(world.notes(), times(reads)).notes("shop", subject.url());
    verify(world.ledger(), times(reads)).update(eq(subject.url()), eq("shop"), eq(taskId), any());
  }

  @Test
  void readsRequestOnceWhereItIsListedAndHoldsRow() {
    LedgerRow held = LedgerRow.of("https://h/a/b/9", "shop", "t1");
    Subject subject = new Subject("shop", held.url(), "r", "t1");
    world.ledgerHolds(held);
    world.listsSubjects(subject);
    world.notesAre(held.url(), world.noNotes());

    world.job().run();

    verify(world.notes(), times(1)).notes("shop", held.url());
  }
}
