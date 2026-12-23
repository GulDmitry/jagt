package dev.jagt.orchestrator.config;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "orchestrator.usage-limits")
public record UsageLimitsProperties(
    Boolean enabled,
    Duration every,
    List<Integer> thresholds,
    List<Integer> paidThresholds,
    Boolean wakeOnReset,
    PerTask perTask) {

  private static final Duration DEFAULT_EVERY = Duration.ofMinutes(30);
  private static final List<Integer> DEFAULT_LEVELS = List.of(80, 95);

  public UsageLimitsProperties {
    enabled = enabled == null || enabled;
    every = every == null ? DEFAULT_EVERY : every;
    thresholds = thresholds == null ? DEFAULT_LEVELS : List.copyOf(thresholds);
    paidThresholds = paidThresholds == null ? DEFAULT_LEVELS : List.copyOf(paidThresholds);
    wakeOnReset = wakeOnReset != null && wakeOnReset;
    perTask = perTask == null ? PerTask.unset() : perTask;
  }

  public static UsageLimitsProperties defaults() {
    return new UsageLimitsProperties(
        true, DEFAULT_EVERY, DEFAULT_LEVELS, DEFAULT_LEVELS, false, PerTask.unset());
  }

  public UsageLimitsProperties withWakeOnReset(boolean wakeOnReset) {
    return new UsageLimitsProperties(
        enabled, every, thresholds, paidThresholds, wakeOnReset, perTask);
  }

  public UsageLimitsProperties withPerTask(PerTask perTask) {
    return new UsageLimitsProperties(
        enabled, every, thresholds, paidThresholds, wakeOnReset, perTask);
  }

  /** A wake needs a read of the limits, so it follows {@code enabled}. */
  public boolean wakes() {
    return enabled && wakeOnReset;
  }

  /** What one task may spend; a limit left unset is never reached. */
  public record PerTask(
      @Nullable Long tokens, @Nullable Double costUsd, @Nullable Duration wallClock) {

    public static PerTask unset() {
      return new PerTask(null, null, null);
    }

    /** Each limit the task passed with its spent, joined; empty where it passed none. */
    public Optional<String> breach(long spentTokens, double spentCostUsd, Duration took) {
      String passed =
          Stream.of(tokensBreach(spentTokens), costBreach(spentCostUsd), wallClockBreach(took))
              .flatMap(Optional::stream)
              .collect(Collectors.joining("; "));
      return passed.isEmpty() ? Optional.empty() : Optional.of(passed);
    }

    private Optional<String> tokensBreach(long spent) {
      return Optional.ofNullable(tokens)
          .filter(limit -> spent > limit)
          .map(limit -> "tokens: " + spent + " spent, limit " + limit);
    }

    private Optional<String> costBreach(double spent) {
      return Optional.ofNullable(costUsd)
          .filter(limit -> spent > limit)
          .map(limit -> "cost: " + money(spent) + " USD spent, limit " + money(limit) + " USD");
    }

    private Optional<String> wallClockBreach(Duration spent) {
      return Optional.ofNullable(wallClock)
          .filter(limit -> spent.compareTo(limit) > 0)
          .map(limit ->
              "wall clock: "
                  + spent.toMinutes()
                  + " min spent, limit "
                  + limit.toMinutes()
                  + " min");
    }

    private static String money(double amount) {
      return BigDecimal.valueOf(amount).setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
  }
}
