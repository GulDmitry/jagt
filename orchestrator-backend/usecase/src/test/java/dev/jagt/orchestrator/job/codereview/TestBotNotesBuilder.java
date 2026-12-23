package dev.jagt.orchestrator.job.codereview;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.review.AuthorKind;
import dev.jagt.orchestrator.port.codehost.review.RequestNote;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;
import java.util.Optional;
import lombok.With;

@With
public record TestBotNotesBuilder(String thread) {

  public static TestBotNotesBuilder botNotes() {
    return new TestBotNotesBuilder("T1");
  }

  public Answer<List<RequestNote>> build() {
    return new Answer<>(
        Optional.of(
            List.of(
                RequestNote.defaults().withId("5").withThread(thread).withKind(AuthorKind.BOT))),
        TokenUsage.NONE);
  }
}
