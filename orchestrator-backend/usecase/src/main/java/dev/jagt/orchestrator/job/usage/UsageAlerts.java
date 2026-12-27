package dev.jagt.orchestrator.job.usage;

import dev.jagt.orchestrator.flow.role.Point;
import dev.jagt.orchestrator.port.agent.SubscriptionUsage.Paid;
import dev.jagt.orchestrator.port.agent.SubscriptionUsage.Snapshot;
import dev.jagt.orchestrator.port.agent.SubscriptionUsage.Window;
import dev.jagt.orchestrator.port.channel.Notification;
import dev.jagt.orchestrator.service.usage.UsageLimits;
import dev.jagt.orchestrator.task.observe.Writing;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Each event once per period: a window's period ends at its reset, and a level carrying no reset
 * re-arms once it reads below its threshold again.
 */
class UsageAlerts {

  private static final String NO_PERIOD = "-";
  private static final String PAID_START = "paid-start";
  private static final DateTimeFormatter AT = DateTimeFormatter.ofPattern("EEE HH:mm", Locale.ROOT);

  private final List<Integer> thresholds;
  private final List<Integer> paidThresholds;
  private final AlertLedger ledger;
  private final Map<String, String> firedIn = new HashMap<>();

  UsageAlerts(List<Integer> thresholds, List<Integer> paidThresholds, Path file) {
    this.thresholds = thresholds.stream().sorted(Comparator.reverseOrder()).toList();
    this.paidThresholds = paidThresholds.stream().sorted(Comparator.reverseOrder()).toList();
    this.ledger = new AlertLedger(file);
    firedIn.putAll(ledger.kept());
  }

  Told after(Snapshot snapshot) {
    Map<String, String> before = Map.copyOf(firedIn);
    List<Notification> due = told(snapshot);
    return new Told(due, before.equals(firedIn) ? new Writing.Written() : ledger.keep(firedIn));
  }

  private List<Notification> told(Snapshot snapshot) {
    List<Notification> due = new ArrayList<>();
    for (Window window : snapshot.windows()) {
      String period = periodOf(window.resetsAt());
      crossed("window|" + window.name(), window.percentUsed(), thresholds, period)
          .ifPresent(level ->
              due.add(
                  Notification.usage(
                      Point.USAGE.id(),
                      window.name() + " window at " + level + "%",
                      window
                          .resetsAt()
                          .map(at -> "resets " + AT.format(at.atZone(ZoneOffset.UTC)))
                          .orElse("no reset reported"))));
    }
    snapshot.paid().ifPresent(paid -> alertPaid(paid, snapshot, due));
    return due;
  }

  private void alertPaid(Paid paid, Snapshot snapshot, List<Notification> due) {
    spendingSince(snapshot)
        .ifPresent(period -> {
          if (!period.equals(firedIn.put(PAID_START, period))) {
            due.add(
                Notification.usage(
                    Point.USAGE.id(), "paid usage started", UsageLimits.spent(paid)));
          }
        });
    percentOfLimit(paid)
        .flatMap(percent -> crossed("paid", percent, paidThresholds, NO_PERIOD))
        .ifPresent(level ->
            due.add(
                Notification.usage(
                    Point.USAGE.id(),
                    "paid usage at " + level + "% of its limit",
                    UsageLimits.spent(paid))));
  }

  /**
   * The highest threshold first reached in {@code period}, every lower one counted as reached with
   * it.
   */
  private Optional<Integer> crossed(
      String subject, double percent, List<Integer> levels, String period) {
    Optional<Integer> highest = Optional.empty();
    for (int level : levels) {
      String key = subject + "|" + level;
      if (percent < level) {
        if (NO_PERIOD.equals(period)) {
          firedIn.remove(key);
        }
      } else if (!period.equals(firedIn.put(key, period)) && highest.isEmpty()) {
        highest = Optional.of(level);
      }
    }
    return highest;
  }

  /** The period money is flowing in: until the last full window covering every model resets. */
  private Optional<String> spendingSince(Snapshot snapshot) {
    return snapshot.windows().stream()
        .filter(window -> !window.name().contains("-"))
        .filter(window -> window.percentUsed() >= 100)
        .map(window -> periodOf(window.resetsAt()))
        .max(Comparator.naturalOrder());
  }

  /**
   * The nearest hour: a reset read again may differ by a fraction of a second and is still the same
   * period.
   */
  private static String periodOf(Optional<Instant> resetsAt) {
    return resetsAt
        .map(at -> at.plus(Duration.ofMinutes(30)).truncatedTo(ChronoUnit.HOURS).toString())
        .orElse(NO_PERIOD);
  }

  private static Optional<Double> percentOfLimit(Paid paid) {
    if (paid.used().isEmpty()
        || paid.monthlyLimit().isEmpty()
        || paid.monthlyLimit().get().signum() <= 0) {
      return Optional.empty();
    }
    return Optional.of(
        paid.used()
            .get()
            .multiply(BigDecimal.valueOf(100))
            .divide(paid.monthlyLimit().get(), 2, RoundingMode.HALF_UP)
            .doubleValue());
  }

  /** The banners now due, and whether the levels they fired were kept. */
  record Told(List<Notification> due, Writing kept) {}
}
