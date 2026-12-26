package dev.jagt.orchestrator.task.observe;

import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.Optional;

/** What every answer of a paid read carries, so one retry spends the same way over any of them. */
public interface PaidAnswer<T, A extends PaidAnswer<T, A>> {

  Optional<T> facts();

  TokenUsage usage();

  String failure();

  int refusals();

  /** The same answer, told what all the attempts of its read cost. */
  A spent(TokenUsage total, int refused);

  default boolean refused() {
    return refusals() > 0;
  }
}
