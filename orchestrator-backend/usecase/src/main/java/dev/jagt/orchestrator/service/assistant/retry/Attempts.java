package dev.jagt.orchestrator.service.assistant.retry;

import dev.jagt.orchestrator.protocol.Violation;
import dev.jagt.orchestrator.protocol.read.RetryPolicy;
import dev.jagt.orchestrator.task.observe.PaidAnswer;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import lombok.extern.slf4j.Slf4j;

@Slf4j
final class Attempts<T, A extends PaidAnswer<T, A>> {
  private int number;
  private A last;
  private TokenUsage spent = TokenUsage.NONE;
  private int refusals;
  private List<String> corrections = List.of();

  Attempts(A nothing) {
    last = nothing;
  }

  A attempt(
      Function<List<String>, A> ask,
      Predicate<T> usable,
      boolean retryEmpty,
      Function<T, List<Violation>> violations,
      String ref,
      RetryPolicy policy) {
    number++;
    A answer = ask.apply(corrections);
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

  A spend() {
    return last.spent(spent, refusals);
  }

  private String cause(PaidAnswer<?, ?> answer) {
    if (answer.refused()) {
      return answer.failure().isBlank() ? "the read gate refused a tool" : answer.failure();
    }
    return answer.facts().isEmpty()
        ? "no answer"
        : corrections.isEmpty() ? "not usable" : String.join("; ", corrections);
  }
}
