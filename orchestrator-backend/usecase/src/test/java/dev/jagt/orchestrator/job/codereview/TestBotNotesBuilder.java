package dev.jagt.orchestrator.job.codereview;

import dev.jagt.orchestrator.port.codehost.review.AuthorKind;
import dev.jagt.orchestrator.port.codehost.review.RequestNote;
import dev.jagt.orchestrator.task.observe.Billed;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;
import lombok.With;

@With
public record TestBotNotesBuilder(String thread) {

  public static TestBotNotesBuilder botNotes() {
    return new TestBotNotesBuilder("T1");
  }

  public Billed<List<RequestNote>> build() {
    return Billed.read(
        List.of(RequestNote.defaults().withId("5").withThread(thread).withKind(AuthorKind.BOT)),
        TokenUsage.NONE);
  }
}
