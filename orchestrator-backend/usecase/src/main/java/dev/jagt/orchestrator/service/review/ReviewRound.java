package dev.jagt.orchestrator.service.review;

import dev.jagt.orchestrator.flow.deploy.Pipeline;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.port.codehost.OpenThreads;
import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.service.OneLine;
import dev.jagt.orchestrator.service.OriginContext;
import dev.jagt.orchestrator.service.assistant.ReviewReader;
import dev.jagt.orchestrator.task.TaskProject;
import dev.jagt.orchestrator.task.observe.Billed;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.observe.RoundIds;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.net.URI;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * A request's round: the model's read of it, its threads the host's own, and kept for a poll that
 * finds the request as that read left it. A read refused for its credential loses the code host's
 * reach for the project and is never kept; the next read that succeeds ends it.
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class ReviewRound {

  private static final int KEPT = 64;
  private static final String REACH_DRIVER = "review read";

  private final ReviewReader reader;
  private final CodeHost codeHost;
  private final Reach reach;
  private final Map<String, LastRead> lastReads = Collections.synchronizedMap(new LastReads());

  public Answer<ReviewFacts> read(TaskProject taskProject, String reviewRequestUrl) {
    String taskId = taskProject.taskId();
    String project = taskProject.project();
    Optional<String> fingerprint = fingerprint(project, reviewRequestUrl);
    Optional<Reading<OpenThreads>> notesFirst =
        fingerprint.map(_ -> codeHost.openThreads(project, reviewRequestUrl));
    Optional<String> mark =
        fingerprint.flatMap(read ->
            notesFirst
                .flatMap(ReviewRound::opened)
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
    Billed<ReviewFacts> answer = reader.read(taskId, reviewRequestUrl);
    settleReach(project, reviewRequestUrl, answer);
    Optional<ReviewFacts> read = answer.facts();
    if (read.isEmpty() && !answer.refused() && !(answer.reading() instanceof Reading.Refused<?>)) {
      mark.ifPresent(
          said -> lastReads.put(reviewRequestUrl, new LastRead(said, read, answer.failure())));
    }
    if (read.isEmpty() || !read.get().request().exists()) {
      return answered(read, answer);
    }
    Reading<OpenThreads> notes =
        notesFirst.orElseGet(() -> codeHost.openThreads(project, reviewRequestUrl));
    if (!(notes instanceof Reading.Read)) {
      log.atWarn()
          .setMessage("note ids not read")
          .addKeyValue("ref", reviewRequestUrl)
          .addKeyValue("cause", notes.words())
          .log();
    }
    ReviewFacts facts = withThreads(read.get(), opened(notes).orElse(OpenThreads.NONE));
    mark.ifPresent(
        said -> lastReads.put(reviewRequestUrl, new LastRead(said, Optional.of(facts), "")));
    return answered(Optional.of(facts), answer);
  }

  private static Answer<ReviewFacts> answered(
      Optional<ReviewFacts> facts, Billed<ReviewFacts> paid) {
    return new Answer<>(facts, paid.usage(), paid.failure(), paid.refusals(), Optional.empty());
  }

  /**
   * The ids the host names for {@code facts}' round, the failing jobs of its pipeline read only
   * while the checks are red; unread where red checks name no failing job.
   */
  public RoundIds roundIds(TaskProject taskProject, String reviewRequestUrl, ReviewFacts facts) {
    boolean red = Pipeline.of(facts.pipeline().status()) == Pipeline.RED;
    RoundIds ids =
        codeHost.roundIds(
            taskProject.project(), reviewRequestUrl, red ? facts.pipeline().url() : "");
    return red && ids instanceof RoundIds.Read read && read.failingJobs().isEmpty()
        ? RoundIds.unread(Observation.Cause.UNPARSED)
        : ids;
  }

  private static ReviewFacts withThreads(ReviewFacts model, OpenThreads open) {
    return new ReviewFacts(
            model.request(),
            model.pipeline(),
            new ReviewFacts.Discussion(
                open.threads(), List.of(), open.newestNotes(), open.omitted()))
        .answeredBy(open.signedInAs());
  }

  private void settleReach(String project, String reviewRequestUrl, Billed<ReviewFacts> answer) {
    String host = URI.create(reviewRequestUrl).getHost();
    if (host == null) {
      return;
    }
    if (answer.reading() instanceof Reading.Read<ReviewFacts>) {
      reach.reached(project, REACH_DRIVER, host);
    } else if (answer.reading() instanceof Reading.Refused<ReviewFacts>) {
      reach.lost(
          new ReachLost(
                  REACH_DRIVER,
                  host,
                  List.of(),
                  Objects.requireNonNullElse(OneLine.clipped(answer.failure()), ""))
              .withProject(project));
    }
  }

  private Optional<LastRead> kept(String reviewRequestUrl, Optional<String> mark) {
    if (mark.isEmpty() || OriginContext.current() != ActionOrigin.AUTO_REVIEW) {
      return Optional.empty();
    }
    return Optional.ofNullable(lastReads.get(reviewRequestUrl))
        .filter(last -> last.mark().equals(mark.get()));
  }

  private Optional<String> fingerprint(String project, String reviewRequestUrl) {
    Reading<String> read = codeHost.requestFingerprint(project, reviewRequestUrl);
    if (!(read instanceof Reading.Read || read instanceof Reading.Gone)) {
      log.atWarn()
          .setMessage("request fingerprint not read")
          .addKeyValue("ref", reviewRequestUrl)
          .addKeyValue("cause", read.words())
          .addKeyValue("effect", "the request is read by the model")
          .log();
    }
    return opened(read).filter(said -> !said.isBlank());
  }

  private static <T> Optional<T> opened(Reading<T> reading) {
    return reading instanceof Reading.Read<T> read ? Optional.of(read.value()) : Optional.empty();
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
