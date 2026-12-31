package dev.jagt.orchestrator.adapter.codehost.cli;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.reach.CredentialRejection;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.service.OneLine;
import dev.jagt.orchestrator.task.observe.Billed;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.Optional;
import java.util.function.Function;

/** How a driver chains reads and words the refusal of an address that is not one. */
public final class HostAnswers {

  private HostAnswers() {}

  /**
   * {@code next} asked of what {@code first} read; a first that read nothing ends it with its own
   * failure.
   */
  public static <T, R> Answer<R> then(Answer<T> first, Function<T, Answer<R>> next) {
    return first.facts().isEmpty() ? failureOf(first) : next.apply(first.facts().get());
  }

  /**
   * What the first of {@code items} that {@code step} finds a value for; a step that read nothing
   * ends it with its own failure, and none found is no facts and no failure.
   */
  public static <T, R> Answer<R> firstFound(
      Iterable<T> items, Function<T, Answer<Optional<R>>> step) {
    for (T item : items) {
      Answer<Optional<R>> found = step.apply(item);
      if (found.facts().isEmpty()) {
        return failureOf(found);
      }
      if (found.facts().get().isPresent()) {
        return new Answer<>(found.facts().get(), TokenUsage.NONE);
      }
    }
    return Answer.unavailable();
  }

  /** What {@code stopped} read nothing of, carried on as the failure of another read. */
  public static <T, R> Answer<R> failureOf(Answer<T> stopped) {
    return new Answer<>(Optional.empty(), TokenUsage.NONE, stopped.failure(), 0, stopped.reach());
  }

  /**
   * The read an answer stands for: its facts, a refusal of the credential, a failure or a host that
   * could not be reached, or nothing where the host gave none and no failure.
   */
  public static <T> Reading<T> reading(Answer<T> answer) {
    if (answer.facts().isPresent()) {
      return new Reading.Read<>(answer.facts().get());
    }
    if (answer.reach().isPresent()) {
      ReachLost lost = answer.reach().get();
      return CredentialRejection.in(lost.said())
          ? new Reading.Refused<>(lost.driver())
          : new Reading.Unreadable<>(Observation.Cause.UNREACHED);
    }
    return answer.failure().isBlank()
        ? new Reading.Gone<>()
        : new Reading.Unreadable<>(Observation.Cause.FAILED);
  }

  /**
   * A paid read's answer as the {@link Billed} reading a port returns: the facts, a refusal of the
   * credential, or a failure; a read nobody got to ask is unreadable.
   */
  public static <T> Billed<T> billed(String seam, Answer<T> answer) {
    Reading<T> reading;
    if (answer.facts().isPresent()) {
      reading = new Reading.Read<>(answer.facts().get());
    } else if (CredentialRejection.in(answer.failure())) {
      reading = new Reading.Refused<>(seam);
    } else {
      reading = new Reading.Unreadable<>(Observation.Cause.FAILED);
    }
    return new Billed<>(reading, answer.usage(), answer.failure(), answer.refusals());
  }

  /** A free read as a {@link Billed} costing nothing, so the host's own words travel on. */
  public static <T> Billed<T> noted(Answer<T> answer) {
    return new Billed<>(reading(answer), answer.usage(), answer.failure(), answer.refusals());
  }

  public static <T> Answer<T> notPipeline(String url) {
    return Answer.failed(TokenUsage.NONE, "not the address of a pipeline: " + OneLine.clipped(url));
  }

  public static <T> Answer<T> notRequest(String url) {
    return Answer.failed(TokenUsage.NONE, "not the address of a request: " + OneLine.clipped(url));
  }

  public static <T> Answer<T> notRemote(String url) {
    return Answer.failed(
        TokenUsage.NONE, "not the address of a repository: " + OneLine.clipped(url));
  }
}
