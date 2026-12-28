package dev.jagt.orchestrator.command.stats;

import dev.jagt.orchestrator.service.task.FinishedTasks;
import dev.jagt.orchestrator.task.FinishedTask;
import dev.jagt.orchestrator.task.usage.DeliveryFigures;
import dev.jagt.orchestrator.task.usage.DeliveryStage;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The delivery lines of `stats`, over the finished tasks. */
@Component
@RequiredArgsConstructor
public class DeliveryRenderer {

  private static final String ROW = "%-10s %7s %7s %6s%n";

  private final FinishedTasks finished;

  String render() {
    List<FinishedTask> records = finished.all();
    DeliveryFigures delivery = DeliveryFigures.over(records);
    StringBuilder out =
        new StringBuilder(
            "delivery — time to market of finished tasks: from a task's first step to its first"
                + " entry into each stage\n\n");
    out.append(String.format(ROW, "STAGE", "MEDIAN", "P85", "TASKS"));
    for (DeliveryStage stage : DeliveryStage.values()) {
      int count = delivery.count(stage);
      out.append(
          count == 0
              ? String.format(ROW, stage.label(), "-", "-", 0)
              : String.format(
                  ROW,
                  stage.label(),
                  DurationFormat.compact(delivery.median(stage)),
                  DurationFormat.compact(delivery.p85(stage)),
                  count));
    }
    return out.append('\n')
        .append(
            share(
                "approved at first review",
                delivery.approvedOnce(),
                delivery.approved(),
                "tasks that reached approval"))
        .append(
            share(
                "attempts reaching merge",
                delivery.deployedRounds(),
                delivery.rounds(),
                "rounds out for review"))
        .append(stops(delivery))
        .append(versions(records))
        .toString();
  }

  private static String versions(List<FinishedTask> records) {
    Map<String, List<FinishedTask>> byVersion =
        records.stream()
            .filter(FinishedTask::judged)
            .collect(
                Collectors.groupingBy(
                    task -> task.stamp().judgedUnder(), TreeMap::new, Collectors.toList()));
    StringBuilder lines = new StringBuilder();
    byVersion.forEach((version, tasks) ->
        lines.append(
            "%s: %d judged, %d passed, %d passed then reverted, %d failed then deployed%n"
                .formatted(
                    version,
                    tasks.size(),
                    tasks.stream().filter(FinishedTask::passed).count(),
                    tasks.stream().filter(FinishedTask::passedThenReverted).count(),
                    tasks.stream().filter(FinishedTask::failedThenDeployed).count())));
    return byVersion.isEmpty() ? "" : "verdicts by version:\n" + lines;
  }

  private static String share(String label, int part, int whole, String of) {
    return whole == 0
        ? "%s: unknown (no %s)%n".formatted(label, of)
        : String.format(
            Locale.ROOT,
            "%s: %d of %d %s (%d%%)%n",
            label,
            part,
            whole,
            of,
            Math.round(100.0 * part / whole));
  }

  private static String stops(DeliveryFigures delivery) {
    return "stops by reason: "
        + (delivery.stops().isEmpty()
            ? "none"
            : delivery.stopsByCount().stream()
                .map(entry -> entry.getKey().reason() + " " + entry.getValue())
                .collect(Collectors.joining(", ")))
        + "\n";
  }
}
