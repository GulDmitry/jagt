package dev.jagt.orchestrator.job.refine;

import static dev.jagt.orchestrator.job.refine.TestRefineSettingsBuilder.refineSettings;
import static dev.jagt.orchestrator.testing.TestUnreadBuilder.unread;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.refine.RefineSettings.Settings;
import dev.jagt.orchestrator.job.refine.proposal.ClassEvent;
import dev.jagt.orchestrator.job.refine.proposal.ClassEvent.Kind;
import dev.jagt.orchestrator.job.refine.proposal.ClassLedger;
import dev.jagt.orchestrator.job.refine.proposal.Clusters;
import dev.jagt.orchestrator.port.codehost.review.AuthorKind;
import dev.jagt.orchestrator.port.codehost.review.RequestChange;
import dev.jagt.orchestrator.port.codehost.review.RequestNote;
import dev.jagt.orchestrator.port.codehost.review.RequestNotes;
import dev.jagt.orchestrator.port.codehost.review.RequestState;
import dev.jagt.orchestrator.port.host.Layout;
import dev.jagt.orchestrator.task.observe.Billed;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.json.JsonMapper;

class RequestSettlingReasonTest {

  private static final String REQUEST = "https://host.invalid/r/1";

  @TempDir private Path data;

  private final RequestNotes notes = mock(RequestNotes.class);
  private final FakeClock clock = new FakeClock();
  private final Settings settings = refineSettings().withProject("proj").build();
  private ClassLedger ledger;
  private RequestSettling settling;

  @BeforeEach
  void proposeAndCloseTheRequestOfFirstClass() {
    ledger = new ClassLedger(new JsonMapper(), new Layout(data, null));
    settling = new RequestSettling(notes, ledger, new Clusters(clock), clock);
    ledger.record(new ClassEvent("a", Kind.PROPOSED, 1, REQUEST));
    when(notes.change("proj", REQUEST))
        .thenReturn(
            Billed.read(RequestChange.defaults().withState(RequestState.CLOSED), TokenUsage.NONE));
  }

  static List<Arguments> notesAndReason() {
    RequestNote person = RequestNote.defaults();
    return List.of(
        Arguments.of(
            List.of(
                person.withBody("too  broad"),
                person.withBody("  a rule\nfor one task\n"),
                person.withKind(AuthorKind.BOT).withBody("pipeline red")),
            "a rule for one task"),
        Arguments.of(
            List.of(person.withBody("a rule for one task"), person.withBody(" \n ")),
            "a rule for one task"),
        Arguments.of(List.of(person.withBody("x".repeat(400))), "x".repeat(300)),
        Arguments.of(List.of(person.withKind(AuthorKind.BOT).withBody("pipeline red")), ""),
        Arguments.of(List.of(), ""));
  }

  @ParameterizedTest
  @MethodSource("notesAndReason")
  @Tag("scenario:refine-requests/a-request-is-closed-unmerged")
  void keepsThePersonsNewestNoteAsTheReasonOfRejection(List<RequestNote> written, String reason) {
    when(notes.notes("proj", REQUEST)).thenReturn(Billed.read(written, TokenUsage.NONE));

    settling.settle(settings);

    assertThat(ledger.events().getLast())
        .isEqualTo(new ClassEvent("a", Kind.REJECTED, clock.millis(), REQUEST, reason));
  }

  @Test
  @Tag("scenario:refine-requests/a-request-is-closed-unmerged")
  void countsTheClosedClassAsSettled() {
    when(notes.notes("proj", REQUEST)).thenReturn(Billed.read(List.of(), TokenUsage.NONE));

    int settled = settling.settle(settings);

    assertThat(settled).isEqualTo(1);
  }

  @Test
  @Tag("scenario:refine-requests/the-notes-cannot-be-read")
  void recordsNothingWhereTheNotesOfClosedRequestCannotBeRead() {
    when(notes.notes("proj", REQUEST)).thenReturn(unread().withFailure("offline").build());

    int settled = settling.settle(settings);

    assertThat(settled).isZero();
    assertThat(ledger.events()).hasSize(1);
  }
}
