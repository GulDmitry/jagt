package dev.jagt.orchestrator.task.observe;

import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.Optional;

/**
 * What one paid read of an outside source answers: the {@link Reading} and what asking cost. A
 * failed call was paid for all the same. {@code failure} is the read's own sentence for what
 * stopped it, blank where none was given; {@code refusals} counts the calls the read gate refused.
 */
public record Billed<T>(Reading<T> reading, TokenUsage usage, String failure, int refusals)
    implements PaidAnswer<T, Billed<T>> {

  public static <T> Billed<T> read(T value, TokenUsage usage) {
    return new Billed<>(new Reading.Read<>(value), usage, "", 0);
  }

  /** Nobody got to ask, so it cost nothing. */
  public static <T> Billed<T> unreadable() {
    return new Billed<>(new Reading.Unreadable<>(Observation.Cause.FAILED), TokenUsage.NONE, "", 0);
  }

  @Override
  public Optional<T> facts() {
    return reading instanceof Reading.Read<T>(T value) ? Optional.of(value) : Optional.empty();
  }

  @Override
  public Billed<T> spent(TokenUsage total, int refused) {
    return new Billed<>(reading, total, failure, refused);
  }
}
