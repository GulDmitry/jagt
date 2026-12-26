package dev.jagt.orchestrator.adapter.codehost.cli;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.reach.CredentialRejection;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.service.OneLine;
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
