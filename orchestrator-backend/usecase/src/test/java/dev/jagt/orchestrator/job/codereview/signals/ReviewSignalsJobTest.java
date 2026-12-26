package dev.jagt.orchestrator.job.codereview.signals;

import static dev.jagt.orchestrator.testing.TestUnreadBuilder.unread;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.job.codereview.request.ReviewSubjects;
import dev.jagt.orchestrator.job.codereview.request.Subject;
import dev.jagt.orchestrator.port.codehost.review.RequestChange;
import dev.jagt.orchestrator.port.codehost.review.RequestState;
import dev.jagt.orchestrator.task.observe.Billed;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ReviewSignalsJobTest {

  private final SignalRecorder recorder = mock(SignalRecorder.class);
  private final ReviewSignalsWorldModel world = ReviewSignalsWorldModel.of(recorder);

  @Test
  void failedReactionReadWritesNoLine() {
    when(world.ledger().requests()).thenReturn(List.of(world.row()));
    world.listsNothing();
    world.notesAre(world.row().url(), world.onlyOurs());
    when(world.notes().reactions(anyString(), anyString(), anyList()))
        .thenReturn(unread().withFailure("rate limit exceeded").build());

    JobOutcome outcome = world.job().run();

    verify(recorder, never()).record(any(), any(), any(), any());
    verify(recorder, never()).ended(any(), any());
    assertThat(outcome).isEqualTo(JobOutcome.faulted("rate limit exceeded"));
  }

  @Test
  void requestNoLongerListedIsReadOnceMoreAndItsRowEnds() {
    when(world.ledger().requests()).thenReturn(List.of(world.row()));
    world.listsNothing();
    world.notesAre(world.row().url(), world.noNotes());

    world.job().run();

    verify(recorder).ended(world.row(), "no longer listed by the host");
  }

  @Test
  void rowIsKeptWhenTheListingOfItsProjectFailed() {
    when(world.ledger().requests()).thenReturn(List.of(world.row()));
    when(world.subjects().list()).thenReturn(new ReviewSubjects.Listing(List.of(), Set.of("shop")));
    world.notesAre(world.row().url(), world.noNotes());

    world.job().run();

    verify(recorder, never()).ended(any(), any());
  }

  @ParameterizedTest
  @CsvSource({"MERGED,1", "CLOSED,1", "OPEN,0"})
  void requestStillListedEndsItsRowOnlyWhereTheHostSaysItIsOver(RequestState state, int ends) {
    when(world.ledger().requests()).thenReturn(List.of(world.row()));
    world.listsSubjects(new Subject("shop", world.row().url(), "r", ""));
    world.notesAre(world.row().url(), world.noNotes());
    when(world.notes().change("shop", world.row().url()))
        .thenReturn(Billed.read(RequestChange.defaults().withState(state), TokenUsage.NONE));

    world.job().run();

    verify(recorder, times(ends)).ended(world.row(), "merged or closed on the host");
  }
}
