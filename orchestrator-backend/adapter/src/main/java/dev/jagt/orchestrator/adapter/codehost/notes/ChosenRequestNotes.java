package dev.jagt.orchestrator.adapter.codehost.notes;

import dev.jagt.orchestrator.adapter.codehost.CodeHostChoice;
import dev.jagt.orchestrator.adapter.codehost.HostSettings;
import dev.jagt.orchestrator.adapter.codehost.cli.HostAnswers;
import dev.jagt.orchestrator.job.codereview.request.Digests;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.review.NoteDraft;
import dev.jagt.orchestrator.port.codehost.review.Reaction;
import dev.jagt.orchestrator.port.codehost.review.RequestChange;
import dev.jagt.orchestrator.port.codehost.review.RequestNote;
import dev.jagt.orchestrator.port.codehost.review.RequestNotes;
import dev.jagt.orchestrator.port.codehost.review.ReviewRequest;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.OneLine;
import dev.jagt.orchestrator.task.observe.Billed;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Asks the notes driver of the code host the project's {@code jagt.yml} chose, read on every call.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ChosenRequestNotes implements RequestNotes {

  private final ConfigService configService;
  private final List<NotesDriver> drivers;
  private final UnlistedBots unlisted;

  @Override
  public Billed<List<ReviewRequest>> awaitingReview(String project, String remoteUrl) {
    return HostAnswers.noted(
        ask(project, (driver, host) -> driver.awaitingReview(host, remoteUrl)));
  }

  @Override
  public Billed<RequestChange> change(String project, String requestUrl) {
    return HostAnswers.noted(ask(project, (driver, host) -> driver.change(host, requestUrl)));
  }

  @Override
  public Billed<List<RequestNote>> notes(String project, String requestUrl) {
    Answer<List<RequestNote>> read = ask(project, (driver, host) -> driver.notes(host, requestUrl));
    read.facts().ifPresent(notes -> unlisted.warn(project, notes));
    return HostAnswers.noted(read);
  }

  @Override
  public Answer<String> post(String project, String requestUrl, NoteDraft draft) {
    Answer<String> answer = ask(project, (driver, host) -> driver.post(host, requestUrl, draft));
    if (answer.facts().isPresent()) {
      log.atInfo()
          .setMessage("request note posted")
          .addKeyValue("project", project)
          .addKeyValue("url", requestUrl)
          .addKeyValue("replyTo", draft.replyTo())
          .addKeyValue("note", answer.facts().get())
          .addKeyValue("chars", draft.body().length())
          .addKeyValue("hash", Digests.of(draft.body()))
          .log();
    } else {
      log.atWarn()
          .setMessage("request note post failed")
          .addKeyValue("project", project)
          .addKeyValue("url", requestUrl)
          .addKeyValue("replyTo", draft.replyTo())
          .addKeyValue("chars", draft.body().length())
          .addKeyValue("hash", Digests.of(draft.body()))
          .addKeyValue("cause", OneLine.clipped(answer.failure()))
          .addKeyValue("effect", "the note is not posted")
          .log();
    }
    return answer;
  }

  @Override
  public Billed<Map<String, Reaction>> reactions(
      String project, String requestUrl, List<String> noteIds) {
    return HostAnswers.noted(
        ask(project, (driver, host) -> driver.reactions(host, requestUrl, noteIds)));
  }

  private <T> Answer<T> ask(
      String project, BiFunction<NotesDriver, HostSettings, Answer<T>> question) {
    return CodeHostChoice.ask(configService, project, drivers, NotesDriver::kinds, question);
  }
}
