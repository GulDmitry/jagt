package dev.jagt.orchestrator.job.codereview.signals;

import static dev.jagt.orchestrator.testing.TestUnreadBuilder.unread;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.codehost.review.AuthorKind;
import dev.jagt.orchestrator.port.codehost.review.Reaction;
import dev.jagt.orchestrator.port.codehost.review.RequestNote;
import dev.jagt.orchestrator.task.observe.Billed;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ReviewSignalsJobReadTest {

  private final SignalRecorder recorder = mock(SignalRecorder.class);
  private final ReviewSignalsWorldModel world = ReviewSignalsWorldModel.of(recorder);

  @Test
  void requestWhoseNotesCouldNotBeReadIsNeitherOpenedNorEnded() {
    world.holdsRowTheHostDoesNotList();
    when(world.notes().notes("shop", world.row().url())).thenReturn(unread().build());

    world.job().run();

    verify(recorder, never()).ended(any(), any());
    verify(recorder, never()).opened(any());
  }

  @Test
  void requestWhoseRatingsWereRecordedEndsItsRowWhereTheHostNoLongerListsIt() {
    world.holdsRowTheHostDoesNotList();
    world.notesAre(world.row().url(), world.onlyOurs());
    when(world.notes().reactions(anyString(), anyString(), anyList()))
        .thenReturn(Billed.read(Map.of("5", new Reaction(1, 0)), TokenUsage.NONE));

    world.job().run();

    verify(recorder).ended(world.row(), "no longer listed by the host");
  }

  @Test
  void markedNoteOfPersonIsNotRatedAsTheReviewersOwn() {
    world.holdsRowTheHostDoesNotList();
    world.notesAre(
        world.row().url(),
        Billed.read(List.of(world.ours().withKind(AuthorKind.PERSON)), TokenUsage.NONE));

    world.job().run();

    verify(world.notes(), never()).reactions(anyString(), anyString(), anyList());
  }

  @Test
  void noteOfTheActingAccountWithoutTheMarkerIsNotRated() {
    world.holdsRowTheHostDoesNotList();
    world.notesAre(
        world.row().url(),
        Billed.read(
            List.of(
                RequestNote.defaults()
                    .withId("5")
                    .withKind(AuthorKind.ACTOR)
                    .withBody("a plain remark")),
            TokenUsage.NONE));

    world.job().run();

    verify(world.notes(), never()).reactions(anyString(), anyString(), anyList());
  }
}
