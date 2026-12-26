package dev.jagt.orchestrator.port.assistant;

import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.task.observe.PaidAnswer;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.Optional;
import java.util.function.Function;

/**
 * One question to a model plus what it cost. Empty {@code facts} = unavailable or failed; the usage
 * is reported all the same, a call that failed having been paid for. {@code failure} is the read's
 * own sentence for what stopped it, blank where none was given. {@code refused} marks a read
 * stopped by a tool the read gate refused: the same question is refused again; {@code refusals}
 * counts the calls it refused. {@code reach} is set where the failure is jagt's own lost reach.
 */
public record Answer<T>(
    Optional<T> facts, TokenUsage usage, String failure, int refusals, Optional<ReachLost> reach)
    implements PaidAnswer<T, Answer<T>> {

  public Answer(Optional<T> facts, TokenUsage usage, String failure, boolean refused) {
    this(facts, usage, failure, refused ? 1 : 0, Optional.empty());
  }

  public Answer(Optional<T> facts, TokenUsage usage, String failure) {
    this(facts, usage, failure, false);
  }

  public Answer(Optional<T> facts, TokenUsage usage) {
    this(facts, usage, "");
  }

  @Override
  public Answer<T> spent(TokenUsage total, int refused) {
    return new Answer<>(facts, total, failure, refused, reach);
  }

  public static <T> Answer<T> failed(TokenUsage usage, String failure) {
    return new Answer<>(Optional.empty(), usage, failure);
  }

  /**
   * The read failed because jagt cannot reach the party at all, which is jagt's failure and no
   * task's.
   */
  public static <T> Answer<T> unreached(ReachLost lost) {
    return new Answer<>(Optional.empty(), TokenUsage.NONE, lost.said(), 0, Optional.of(lost));
  }

  /** Never happened, so it cost nothing. */
  public static <T> Answer<T> unavailable() {
    return new Answer<>(Optional.empty(), TokenUsage.NONE);
  }

  /** Shapes the facts while carrying the cost through untouched. */
  public <R> Answer<R> map(Function<? super T, ? extends R> mapper) {
    return new Answer<>(facts.map(mapper), usage, failure, refusals, reach);
  }
}
