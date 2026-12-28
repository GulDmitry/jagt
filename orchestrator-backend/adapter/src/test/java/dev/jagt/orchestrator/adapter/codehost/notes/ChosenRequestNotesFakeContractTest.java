package dev.jagt.orchestrator.adapter.codehost.notes;

import dev.jagt.orchestrator.port.codehost.review.RequestChange;
import dev.jagt.orchestrator.port.codehost.review.RequestNote;
import dev.jagt.orchestrator.port.codehost.review.RequestNotes;
import dev.jagt.orchestrator.port.codehost.review.ReviewRequest;
import dev.jagt.orchestrator.testing.FakeRequestNotes;
import java.util.List;

class ChosenRequestNotesFakeContractTest extends ChosenRequestNotesContractTest {

  private final RequestNotes notes =
      new FakeRequestNotes()
          .withAwaiting(REMOTE, List.of(new ReviewRequest(REQUEST, "Add a thing", "ada", "abc1")))
          .withRequest(
              REQUEST,
              RequestChange.defaults()
                  .withTitle("Add a thing")
                  .withDescription("It adds a thing.")
                  .withDiff("+a thing"),
              List.of(
                  RequestNote.defaults().withId("n1").withAuthor("ada").withBody("Null here"),
                  RequestNote.defaults()
                      .withId("n2")
                      .withAuthor("grace")
                      .withBody("Fixed, thanks")));

  @Override
  RequestNotes notes() {
    return notes;
  }
}
