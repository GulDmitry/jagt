package dev.jagt.orchestrator.adapter.codehost.notes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.review.NoteAnchor;
import dev.jagt.orchestrator.port.codehost.review.NoteDraft;
import dev.jagt.orchestrator.port.codehost.review.RequestChange;
import dev.jagt.orchestrator.port.codehost.review.RequestNote;
import dev.jagt.orchestrator.port.codehost.review.RequestNotes;
import dev.jagt.orchestrator.port.codehost.review.ReviewRequest;
import dev.jagt.orchestrator.task.observe.Billed;
import dev.jagt.orchestrator.task.observe.Reading;
import java.util.List;
import org.junit.jupiter.api.Test;

abstract class ChosenRequestNotesContractTest {

  static final String PROJECT = "shop";
  static final String REMOTE = "https://git.example.invalid/shop/web.git";
  static final String QUIET_REMOTE = "https://git.example.invalid/shop/quiet.git";
  static final String REQUEST = "https://git.example.invalid/shop/web/pull/5";
  static final String UNKNOWN_REQUEST = "https://git.example.invalid/shop/web/pull/99";

  abstract RequestNotes notes();

  @Test
  void awaitingReviewListsTheRequestTheHostNamesForReview() {
    assertThat(notes().awaitingReview(PROJECT, REMOTE).facts())
        .hasValueSatisfying(requests ->
            assertThat(requests)
                .extracting(ReviewRequest::url, ReviewRequest::title, ReviewRequest::author)
                .containsExactly(tuple(REQUEST, "Add a thing", "ada")));
  }

  @Test
  void awaitingReviewListsNoRequestForTheRepositoryWithNone() {
    assertThat(notes().awaitingReview(PROJECT, QUIET_REMOTE).facts()).contains(List.of());
  }

  @Test
  void changeAnswersTheDescriptionAndTheDiffOfTheRequest() {
    assertThat(notes().change(PROJECT, REQUEST).facts())
        .hasValueSatisfying(change -> {
          assertThat(change.title()).isEqualTo("Add a thing");
          assertThat(change.description()).isEqualTo("It adds a thing.");
          assertThat(change.diff()).isEqualTo("+a thing");
        });
  }

  @Test
  void changeFailsForTheRequestTheHostDoesNotHold() {
    Billed<RequestChange> change = notes().change(PROJECT, UNKNOWN_REQUEST);

    assertThat(change.reading()).isInstanceOf(Reading.Unreadable.class);
    assertThat(change.failure()).isNotBlank();
  }

  @Test
  void notesAnswersEveryNoteOnTheRequestWhoeverWroteIt() {
    assertThat(notes().notes(PROJECT, REQUEST).facts())
        .hasValueSatisfying(read ->
            assertThat(read)
                .extracting(RequestNote::id, RequestNote::author, RequestNote::body)
                .containsExactly(
                    tuple("n1", "ada", "Null here"), tuple("n2", "grace", "Fixed, thanks")));
  }

  @Test
  void notesFailsForTheRequestTheHostDoesNotHold() {
    Billed<List<RequestNote>> read = notes().notes(PROJECT, UNKNOWN_REQUEST);

    assertThat(read.reading()).isInstanceOf(Reading.Unreadable.class);
    assertThat(read.failure()).isNotBlank();
  }

  @Test
  void postAnswersTheIdOfTheNoteTheHostKept() {
    Answer<String> posted =
        notes().post(PROJECT, REQUEST, new NoteDraft("Looks good", "", NoteAnchor.NONE));

    assertThat(posted.facts()).hasValueSatisfying(id -> assertThat(id).isNotBlank());
  }

  @Test
  void reactionsAnswerNothingForHostThatCannotSayNeverZero() {
    Billed<?> reactions = notes().reactions(PROJECT, REQUEST, List.of("n1"));

    assertThat(reactions.reading()).isInstanceOf(Reading.Gone.class);
    assertThat(reactions.failure()).isBlank();
  }
}
