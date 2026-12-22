package dev.jagt.orchestrator.stand.adversary;

import dev.jagt.orchestrator.adapter.replay.RecordingLine;
import dev.jagt.orchestrator.stand.Script;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * A recording with a wrong act played into some of its turns, and the acts in the order they were
 * chosen.
 */
public record AdversarialPlan(List<RecordingLine> lines, List<Fault> faults) {

  private static final int SEEDS = 1000;

  /** One line per act, the sequence a failure is filed with. */
  public String describe() {
    return faults.stream().map(Fault::line).collect(Collectors.joining("\n"));
  }

  /**
   * One row of the fault simulation's schedule file that replays this plan, its seed taken from the
   * events.
   */
  public String schedule(String outcome) {
    String events =
        faults.stream()
                .flatMap(
                    fault -> Stream.concat(fault.act().simulated().stream(), Stream.of("tick")))
                .collect(Collectors.joining(", "))
            + ", tick, tick";
    int seed = Math.floorMod(events.hashCode(), SEEDS);
    return "adversarial-" + seed + " | " + seed + " | " + events + " | " + outcome;
  }

  /** The script with the events the plan's acts make around the turns. */
  public Script script(Script base) {
    return faults.stream()
        .flatMap(fault -> fault.act().around().stream())
        .reduce(base, Script::with, (_, later) -> later);
  }

  /** An outcome as the schedule file spells it. */
  public static String outcomeOf(boolean deployed, String stopTrigger, String status) {
    if (deployed) {
      return "deploys";
    }
    return stopTrigger.isBlank() ? "stalls " + status : "stops " + stopTrigger;
  }

  /** {@code status} is blank unless the act names one. */
  public record Fault(String step, AdversarialAct act, String status) {

    String line() {
      return step + ": " + act + (status.isBlank() ? "" : " " + status);
    }
  }
}
