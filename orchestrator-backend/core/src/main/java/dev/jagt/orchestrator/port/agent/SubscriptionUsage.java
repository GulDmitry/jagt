package dev.jagt.orchestrator.port.agent;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * What the agent CLI's subscription has used of its windows, selected by {@code
 * orchestrator.agent.cli}.
 */
@FunctionalInterface
public interface SubscriptionUsage {

  Answer read();

  /** Exactly one of three: read, a login holding no subscription, or a read that failed. */
  sealed interface Answer {}

  record Read(Snapshot snapshot) implements Answer {}

  record NoSubscription() implements Answer {}

  /** {@code cause} names what stopped the read and never carries a credential. */
  record Unreadable(String cause) implements Answer {}

  record Snapshot(List<Window> windows, Optional<Paid> paid) {

    /** The windows at their limit. */
    public List<Window> exhausted() {
      return windows.stream().filter(window -> window.percentUsed() >= 100).toList();
    }

    /** The latest reset of the windows at their limit; empty where none is, or one has no reset. */
    public Optional<Instant> fullUntil() {
      List<Window> full = exhausted();
      if (full.isEmpty() || full.stream().anyMatch(window -> window.resetsAt().isEmpty())) {
        return Optional.empty();
      }
      return full.stream().map(window -> window.resetsAt().get()).max(Comparator.naturalOrder());
    }
  }

  /**
   * {@code name} is {@code 5h}, {@code week} or {@code week-<model>}; a window may carry no reset
   * yet.
   */
  record Window(String name, double percentUsed, Optional<Instant> resetsAt) {}

  /**
   * What is billed once a window runs out. A vendor reporting only a prepaid {@code balance}
   * answers no {@code used} or {@code monthlyLimit}.
   */
  record Paid(
      Optional<BigDecimal> used,
      Optional<BigDecimal> monthlyLimit,
      String currency,
      Optional<BigDecimal> balance) {}
}
