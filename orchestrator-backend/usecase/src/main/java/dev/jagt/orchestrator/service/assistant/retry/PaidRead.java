package dev.jagt.orchestrator.service.assistant.retry;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.protocol.Violation;
import dev.jagt.orchestrator.protocol.read.RetryPolicy;
import dev.jagt.orchestrator.service.Causes;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.retry.RetryException;
import org.springframework.core.retry.RetryTemplate;
import org.springframework.util.backoff.FixedBackOff;

/**
 * A model's non-answer is indistinguishable from a tool it never found, so the read is sent again
 * carrying what was wrong with the last answer — the same question returns the same answer. Every
 * attempt is paid for, so all are returned as one spend, and an exhausted policy returns the last
 * answer for the caller to judge.
 */
@Slf4j
public final class PaidRead {

  private PaidRead() {}

  public static <T> Answer<T> untilUsable(
      RetryPolicy policy,
      String ref,
      Function<List<String>, Answer<T>> ask,
      Function<T, List<Violation>> violations,
      Predicate<T> usable) {
    return asked(policy, ref, ask, violations, usable, true);
  }

  /** An answer holding nothing is returned as it is: only one holding violations is asked again. */
  public static <T> Answer<T> untilWithoutViolations(
      RetryPolicy policy,
      String ref,
      Function<List<String>, Answer<T>> ask,
      Function<T, List<Violation>> violations) {
    return asked(policy, ref, ask, violations, facts -> violations.apply(facts).isEmpty(), false);
  }

  private static <T> Answer<T> asked(
      RetryPolicy policy,
      String ref,
      Function<List<String>, Answer<T>> ask,
      Function<T, List<Violation>> violations,
      Predicate<T> usable,
      boolean retryEmpty) {
    Attempts<T> attempts = new Attempts<>();
    RetryTemplate template =
        new RetryTemplate(
            org.springframework.core.retry.RetryPolicy.builder()
                .backOff(new FixedBackOff(policy.between().toMillis(), policy.attempts() - 1L))
                .timeout(policy.budget())
                .includes(Unusable.class)
                .build());
    try {
      template.execute(() -> attempts.attempt(ask, usable, retryEmpty, violations, ref, policy));
    } catch (RetryException e) {
      log.atDebug()
          .setMessage("retries ended")
          .addKeyValue("ref", ref)
          .addKeyValue("cause", Causes.of(e))
          .addKeyValue("effect", "the last answer is judged")
          .log();
    }
    return attempts.spend();
  }
}
