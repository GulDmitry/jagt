package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.role.CheckerRole;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.statechart.Configuration;
import dev.jagt.statechart.Macrostep;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.stream.Collectors;

final class ChartExplorerModel {

  private static final int CEILING = 2_000;

  private final TaskChart chart;
  private final ChartSurroundingsModel surroundings;

  ChartExplorerModel(TaskChart chart) {
    this.chart = chart;
    this.surroundings = new ChartSurroundingsModel(chart);
  }

  Set<String> fired() {
    return walk().fired();
  }

  Walk walk() {
    return walkFrom(starts(), _ -> true);
  }

  // Autoplanned is sent only to a task being born.
  Walk walkFromCreation() {
    Configuration born = chart.chart().initial();
    Configuration autoplanned =
        chart
            .chart()
            .step(born, surroundings.around(false, CheckerPhase.NONE), new TaskMove.Autoplanned())
            .configuration();
    return walkFrom(List.of(born, autoplanned), move -> !(move instanceof TaskMove.Autoplanned));
  }

  List<TaskMove> moves() {
    List<CheckerRole> checkers =
        chart.composition().roles().stream()
            .filter(CheckerRegion.class::isInstance)
            .map(role -> ((CheckerRegion) role).role())
            .toList();
    return new ChartMoveUniverseModel(
            checkers.stream().map(CheckerRole::id).toList(),
            checkers.stream().flatMap(role -> role.readSteps().stream()).toList())
        .moves();
  }

  private Walk walkFrom(List<Configuration> starts, Predicate<TaskMove> taken) {
    List<Map.Entry<TaskMove, ChartFacts>> presses = presses(taken);
    List<Map.Entry<TaskMove, ChartFacts>> afterTheStart =
        presses.stream().filter(press -> !offers(press)).toList();
    Set<String> fired = new TreeSet<>();
    Set<String> unclassified = new TreeSet<>();
    Set<String> placed = new HashSet<>();
    Set<Key> seen = new HashSet<>();
    Deque<Configuration> frontier = new ArrayDeque<>();
    starts.stream().filter(start -> seen.add(Key.of(start))).forEach(frontier::add);
    Set<Key> startKeys = new HashSet<>(seen);
    while (!frontier.isEmpty()) {
      Configuration at = frontier.poll();
      List<Map.Entry<TaskMove, ChartFacts>> tried =
          startKeys.contains(Key.of(at)) ? presses : afterTheStart;
      tried.forEach(press ->
          chart.chart().unclassified(at, press.getKey()).stream()
              .map(gap -> press.getKey().getClass().getSimpleName() + " at " + gap)
              .forEach(unclassified::add));
      List<Macrostep<TaskEffect>> steps =
          tried.parallelStream()
              .map(press -> chart.chart().step(at, press.getValue(), press.getKey()))
              .toList();
      for (Macrostep<TaskEffect> step : steps) {
        if (ChartWalkTraceModel.learns(at, step, fired, placed)
            && seen.add(Key.of(step.configuration()))) {
          frontier.add(step.configuration());
        }
      }
    }
    assertThat(seen).hasSizeLessThan(CEILING);
    return new Walk(
        fired,
        unclassified,
        seen.stream().map(Key::states).collect(Collectors.toCollection(HashSet::new)));
  }

  private static boolean offers(Map.Entry<TaskMove, ChartFacts> press) {
    return press.getKey() instanceof TaskMove.Offers;
  }

  private List<Configuration> starts() {
    Configuration initial = chart.chart().initial();
    List<Configuration> starts = new ArrayList<>(List.of(initial));
    Arrays.stream(TaskStatus.values())
        .map(status -> atLifecycle(initial, status))
        .forEach(starts::add);
    Map<String, String> approvedAtWork = new HashMap<>(initial.toPlain());
    approvedAtWork.putAll(
        Map.of(
            "lifecycle", "IN_PROGRESS",
            "request", "OPEN",
            "checks", "READ",
            "approval", "APPROVED",
            "session", "IDLE"));
    starts.add(chart.chart().configuration(approvedAtWork));
    return starts;
  }

  private Configuration atLifecycle(Configuration initial, TaskStatus status) {
    Map<String, String> plain = new HashMap<>(initial.toPlain());
    plain.put("lifecycle", status.name());
    return chart.chart().configuration(plain);
  }

  private List<Map.Entry<TaskMove, ChartFacts>> presses(Predicate<TaskMove> taken) {
    List<Map.Entry<TaskMove, ChartFacts>> presses = new ArrayList<>();
    List<ChartFacts> around = surroundings.surroundings();
    for (TaskMove move : moves().stream().filter(taken).toList()) {
      List<ChartFacts> facts =
          move instanceof TaskMove.Offers ? ChartSurroundingsModel.offered() : around;
      facts.forEach(each -> presses.add(Map.entry(move, each)));
    }
    return presses;
  }

  private record Key(Map<String, String> states, Map<String, String> history) {

    static Key of(Configuration configuration) {
      return new Key(configuration.toPlain(), configuration.history());
    }
  }

  record Walk(Set<String> fired, Set<String> unclassified, Set<Map<String, String>> reached) {}
}
