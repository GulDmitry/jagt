package dev.jagt.orchestrator.service.assistant.retry;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.protocol.Violation;
import dev.jagt.orchestrator.protocol.read.RetryPolicy;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import lombok.extern.slf4j.Slf4j;

@Slf4j
final class Attempts<T> {
  private int number;
  private Answer<T> last = Answer.unavailable();
  private TokenUsage spent = TokenUsage.NONE;
  private int refusals;
  private List<String> corrections = List.of();

  Answer<T> attempt(
      Function<List<String>, Answer<T>> ask,
      Predicate<T> usable,
      boolean retryEmpty,
      Function<T, List<Violation>> violations,
      String ref,
      RetryPolicy policy) {
    number++;
    Answer<T> answer = ask.apply(corrections);
    spent = spent.plus(answer.usage());
    refusals += answer.refusals();
    last = answer;
    if (answer.facts().filter(usable).isPresent() || (!retryEmpty && answer.facts().isEmpty())) {
      return answer;
    }
    corrections =
        answer
            .facts()
            .map(facts -> violations.apply(facts).stream().map(Violation::toString).toList())
            .orElse(List.of());
    log.atWarn()
        .setMessage("paid read unusable")
        .addKeyValue("ref", ref)
        .addKeyValue("cause", cause(answer))
        .addKeyValue("attempt", number)
        .addKeyValue("limit", policy.attempts())
        .log();
    throw answer.refused() ? new AnswerRefused() : new Unusable();
  }

  Answer<T> spend() {
    return new Answer<>(last.facts(), spent, last.failure(), refusals, last.reach());
  }

  private String cause(Answer<?> answer) {
    if (answer.refused()) {
      return answer.failure().isBlank() ? "the read gate refused a tool" : answer.failure();
    }
    return answer.facts().isEmpty()
        ? "no answer"
        : corrections.isEmpty() ? "not usable" : String.join("; ", corrections);
  }
}
