package dev.jagt.orchestrator.job.refine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.refine.RefineSettings.Settings;
import dev.jagt.orchestrator.job.refine.RefineSettings.Threshold;
import dev.jagt.orchestrator.job.refine.change.Replay;
import dev.jagt.orchestrator.job.refine.proposal.ClassEvent;
import dev.jagt.orchestrator.job.refine.proposal.ClassEvent.Kind;
import dev.jagt.orchestrator.job.refine.proposal.ClassLedger;
import dev.jagt.orchestrator.job.refine.proposal.Clusters;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.review.RequestChange;
import dev.jagt.orchestrator.port.codehost.review.RequestNotes;
import dev.jagt.orchestrator.port.codehost.review.RequestState;
import dev.jagt.orchestrator.port.host.Layout;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.json.JsonMapper;

class RequestSettlingTest {

  private static final String REQUEST = "https://host.invalid/r/1";

  @TempDir private Path data;

  private final RequestNotes notes = mock(RequestNotes.class);
  private final FakeClock clock = new FakeClock();
  private final Settings settings =
      new Settings(
          true,
          "proj",
          24,
          new Threshold(3, 30),
          3,
          180,
          java.util.Map.of(),
          new Replay(java.util.List.of(), 30));
  private ClassLedger ledger;
  private RequestSettling settling;

  @BeforeEach
  void proposeClassA() {
    ledger = new ClassLedger(new JsonMapper(), new Layout(data, null));
    settling = new RequestSettling(notes, ledger, new Clusters(clock), clock);
    ledger.record(new ClassEvent("a", Kind.PROPOSED, 1, REQUEST));
  }

  @Test
  @Tag("scenario:refine-requests/a-request-is-merged")
  void recordsAcceptedNamingTheRequestWhereTheRequestIsMerged() {
    when(notes.change("proj", REQUEST))
        .thenReturn(
            new Answer<>(
                Optional.of(RequestChange.defaults().withState(RequestState.MERGED)),
                TokenUsage.NONE));

    int settled = settling.settle(settings);

    assertThat(settled).isEqualTo(1);
    assertThat(ledger.events())
        .contains(new ClassEvent("a", Kind.ACCEPTED, clock.millis(), REQUEST));
  }

  @ParameterizedTest
  @CsvSource({"MERGED,REMOVED", "CLOSED,KEPT"})
  @Tag("scenario:refine-requests/a-removal-is-merged")
  @Tag("scenario:refine-requests/a-removal-is-closed-unmerged")
  void recordsRemovedOrKeptNamingTheRequestWhereRemovalRequestIsSettled(
      RequestState state, Kind recorded) {
    ledger.record(new ClassEvent("a", Kind.ACCEPTED, 2, REQUEST));
    ledger.record(new ClassEvent("a", Kind.REMOVAL, 3, "https://host.invalid/r/2"));
    when(notes.change("proj", "https://host.invalid/r/2"))
        .thenReturn(
            new Answer<>(Optional.of(RequestChange.defaults().withState(state)), TokenUsage.NONE));
    when(notes.notes("proj", "https://host.invalid/r/2"))
        .thenReturn(new Answer<>(Optional.of(java.util.List.of()), TokenUsage.NONE));

    settling.settle(settings);

    assertThat(ledger.events())
        .contains(new ClassEvent("a", recorded, clock.millis(), "https://host.invalid/r/2"));
  }

  @Test
  @Tag("scenario:refine-requests/a-request-is-still-open")
  void recordsNothingWhereTheRequestIsStillOpen() {
    when(notes.change("proj", REQUEST))
        .thenReturn(
            new Answer<>(
                Optional.of(RequestChange.defaults().withState(RequestState.OPEN)),
                TokenUsage.NONE));

    int settled = settling.settle(settings);

    assertThat(settled).isZero();
    assertThat(ledger.events()).hasSize(1);
  }

  @Test
  @Tag("scenario:refine-requests/the-host-cannot-be-read")
  void recordsNothingWhereTheHostCannotBeRead() {
    when(notes.change("proj", REQUEST)).thenReturn(Answer.failed(TokenUsage.NONE, "offline"));

    int settled = settling.settle(settings);

    assertThat(settled).isZero();
    assertThat(ledger.events()).hasSize(1);
  }

  @Test
  @Tag("scenario:refine-requests/a-settled-class-is-not-read-again")
  void asksNothingOfClassWhoseRequestIsAlreadySettled() {
    ledger.record(new ClassEvent("a", Kind.ACCEPTED, 2, REQUEST));

    settling.settle(settings);

    verify(notes, never()).change(any(), any());
  }

  @Test
  @Tag("scenario:refine-requests/no-project-is-named")
  void asksNothingWhereNoProjectIsNamed() {
    settling.settle(Settings.defaults(true));

    verify(notes, never()).change(any(), any());
  }
}
