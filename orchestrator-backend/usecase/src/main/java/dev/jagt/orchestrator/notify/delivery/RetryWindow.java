package dev.jagt.orchestrator.notify.delivery;

import dev.jagt.orchestrator.notify.channel.Backoff;
import java.time.Clock;
import java.time.Duration;
import java.util.Optional;
import java.util.OptionalLong;
import org.springframework.stereotype.Component;

/** When a failed delivery may be sent again: after the backoff, and never past its window. */
@Component
public class RetryWindow {

  private final Clock clock;

  public RetryWindow(Clock clock) {
    this.clock = clock;
  }

  /** Seconds to wait before the next try, empty where that try would fall past the window. */
  OptionalLong delayAfter(int failedTry, DeliveryRef ref, Optional<Duration> expires) {
    long seconds = Backoff.seconds(failedTry - 1);
    boolean inWindow =
        expires.isEmpty()
            || !clock.instant().plusSeconds(seconds).isAfter(ref.owedSince().plus(expires.get()));
    return inWindow ? OptionalLong.of(seconds) : OptionalLong.empty();
  }
}
