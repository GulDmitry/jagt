package dev.jagt.orchestrator.service.review;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.port.codehost.OpenThreads;
import dev.jagt.orchestrator.service.OriginContext;
import dev.jagt.orchestrator.service.assistant.ReviewReader;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * A request's round: the model's read of it, its threads the host's own, and kept for a poll that
 * finds the request as that read left it.
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class ReviewRound {

  private static final int KEPT = 64;

  private final ReviewReader reader;
  private final CodeHost codeHost;
  private final Map<String, LastRead> lastReads = Collections.synchronizedMap(new LastReads());

  public Answer<ReviewFacts> read(String taskId, String project, String reviewRequestUrl) {
    Optional<String> fingerprint = fingerprint(project, reviewRequestUrl);
    Optional<Answer<OpenThreads>> notesFirst =
        fingerprint.map(_ -> codeHost.openThreads(project, reviewRequestUrl));
    Optional<String> mark =
        fingerprint.flatMap(read ->
            notesFirst
                .flatMap(Answer::facts)
                .map(open -> read + "\n" + String.join(" ", open.newestNotes())));
    Optional<LastRead> kept = kept(reviewRequestUrl, mark);
    if (kept.isPresent()) {
      log.atInfo()
          .setMessage("review read kept")
          .addKeyValue("task", taskId)
          .addKeyValue("ref", reviewRequestUrl)
          .log();
      return new Answer<>(kept.get().facts(), TokenUsage.NONE, kept.get().failure());
    }
    lastReads.remove(reviewRequestUrl);
    Answer<ReviewFacts> answer = reader.read(taskId, reviewRequestUrl);
    Optional<ReviewFacts> read = answer.facts();
    if (read.isEmpty() && !answer.refused() && answer.reach().isEmpty()) {
      mark.ifPresent(
          said -> lastReads.put(reviewRequestUrl, new LastRead(said, read, answer.failure())));
    }
    if (read.isEmpty() || !read.get().request().exists()) {
      return answer;
    }
    Answer<OpenThreads> notes =
        notesFirst.orElseGet(() -> codeHost.openThreads(project, reviewRequestUrl));
    if (notes.facts().isEmpty()) {
      log.atWarn()
          .setMessage("note ids not read")
          .addKeyValue("ref", reviewRequestUrl)
          .addKeyValue("cause", notes.failure())
          .log();
    }
    ReviewFacts facts = withThreads(read.get(), notes.facts().orElse(OpenThreads.NONE));
    mark.ifPresent(
        said -> lastReads.put(reviewRequestUrl, new LastRead(said, Optional.of(facts), "")));
    return new Answer<>(
        Optional.of(facts), answer.usage(), answer.failure(), answer.refusals(), answer.reach());
  }

  private static ReviewFacts withThreads(ReviewFacts model, OpenThreads open) {
    return new ReviewFacts(
            model.request(),
            model.pipeline(),
            new ReviewFacts.Discussion(
                open.threads(), List.of(), open.newestNotes(), open.omitted()))
        .answeredBy(open.signedInAs());
  }

  private Optional<LastRead> kept(String reviewRequestUrl, Optional<String> mark) {
    if (mark.isEmpty() || OriginContext.current() != ActionOrigin.AUTO_REVIEW) {
      return Optional.empty();
    }
    return Optional.ofNullable(lastReads.get(reviewRequestUrl))
        .filter(last -> last.mark().equals(mark.get()));
  }

  private Optional<String> fingerprint(String project, String reviewRequestUrl) {
    Answer<String> read = codeHost.requestFingerprint(project, reviewRequestUrl);
    if (read.facts().isEmpty() && !read.failure().isBlank()) {
      log.atWarn()
          .setMessage("request fingerprint not read")
          .addKeyValue("ref", reviewRequestUrl)
          .addKeyValue("cause", read.failure())
          .addKeyValue("effect", "the request is read by the model")
          .log();
    }
    return read.facts().filter(said -> !said.isBlank());
  }

  private record LastRead(String mark, Optional<ReviewFacts> facts, String failure) {}

  private static final class LastReads extends LinkedHashMap<String, LastRead> {

    private static final long serialVersionUID = 1L;

    @Override
    protected boolean removeEldestEntry(Map.Entry<String, LastRead> eldest) {
      return size() > KEPT;
    }
  }
}
