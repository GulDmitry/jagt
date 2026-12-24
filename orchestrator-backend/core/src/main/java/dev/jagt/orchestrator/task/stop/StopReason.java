package dev.jagt.orchestrator.task.stop;

import dev.jagt.orchestrator.task.stop.TaskStop.Trigger;
import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/** Who a stop concerns, apart from which guard tripped it; a trigger has one reason or none. */
public enum StopReason {
  DESIGN,
  NOT_REPRODUCIBLE,
  BUDGET,
  PROTECTED_PATH,
  MISSING_CHECK,
  LOOP,
  INFRA;

  private static final Map<Trigger, StopReason> OF_TRIGGER =
      Map.ofEntries(
          Map.entry(Trigger.DESIGN, DESIGN),
          Map.entry(Trigger.NOT_REPRODUCIBLE, NOT_REPRODUCIBLE),
          Map.entry(Trigger.BUDGET, BUDGET),
          Map.entry(Trigger.PROTECTED_PATH, PROTECTED_PATH),
          Map.entry(Trigger.MISSING_CHECK, MISSING_CHECK),
          Map.entry(Trigger.STALLED, LOOP),
          Map.entry(Trigger.SHIPS, LOOP),
          Map.entry(Trigger.ROUNDS, LOOP),
          Map.entry(Trigger.PACE, LOOP),
          Map.entry(Trigger.UNCHANGED_FAILURE, LOOP),
          Map.entry(Trigger.FRESH_STARTS, LOOP),
          Map.entry(Trigger.INFRA, INFRA));

  public static Optional<StopReason> of(Trigger trigger) {
    return Optional.ofNullable(OF_TRIGGER.get(trigger));
  }

  public static Optional<StopReason> ofId(String id) {
    return Arrays.stream(values()).filter(reason -> reason.id().equals(id)).findFirst();
  }

  /** Lowercase and hyphenated: the form in jagt.yml, the stops log and a point id. */
  public String id() {
    return name().toLowerCase(Locale.ROOT).replace('_', '-');
  }
}
