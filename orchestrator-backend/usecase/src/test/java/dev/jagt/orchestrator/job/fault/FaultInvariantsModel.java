package dev.jagt.orchestrator.job.fault;

import ch.qos.logback.classic.Level;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.turn.StatusChange;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * What must hold after every step. S1 and S5 are the reducer's write door, which logs an ERROR when
 * one breaks; S2 and S3 are noted where a relay or a deploy press happens; S4 is a verb or a point
 * told twice; S6 is the history running forward; S7 is an open report no job replaces; and no step
 * leaves a task the reconcile job found stuck, its budget of ticks spent.
 */
final class FaultInvariantsModel implements AutoCloseable {

  private final FaultSceneModel scene;
  private final FaultStandingModel standing;
  private final FakeLogCapture logged = new FakeLogCapture("dev.jagt.orchestrator");
  private final Set<String> breaches = new LinkedHashSet<>();
  private TaskState last;
  private int steps;

  FaultInvariantsModel(FaultSceneModel scene, FaultStandingModel standing) {
    this.scene = scene;
    this.standing = standing;
    last = standing.task();
  }

  void afterStep(FaultEventModel step, List<String> stuck) {
    steps++;
    TaskState now = standing.task();
    Stream.of(noted(), told(), errors(), history(now), replaced(step, last, now), settled(stuck))
        .flatMap(List::stream)
        .map(breach -> "after step " + steps + " " + step.spelled() + ": " + breach)
        .forEach(breaches::add);
    last = now;
  }

  List<String> breaches() {
    return List.copyOf(breaches);
  }

  @Override
  public void close() {
    logged.close();
  }

  private List<String> noted() {
    return scene.trace().breaches();
  }

  private List<String> told() {
    return scene.trace().tellings().toldTwice().stream()
        .map(once -> "S4 told twice: " + once)
        .toList();
  }

  private List<String> errors() {
    return logged.events().stream()
        .filter(event -> event.getLevel().isGreaterOrEqual(Level.ERROR))
        .map(event -> "ERROR line: " + event.getFormattedMessage())
        .distinct()
        .toList();
  }

  private static List<String> settled(List<String> stuck) {
    return stuck.stream().map(line -> "settles within budget: found stuck " + line).toList();
  }

  private static List<String> history(TaskState now) {
    List<StatusChange> history = now.standing().history();
    return IntStream.range(1, history.size())
        .filter(index -> history.get(index).at() < history.get(index - 1).at())
        .mapToObj(index -> "S6 the history runs backwards at " + history.get(index).status())
        .toList();
  }

  private static List<String> replaced(FaultEventModel step, TaskState before, TaskState now) {
    boolean byJob =
        step.group() == FaultEventModel.Group.TICK
            || step.group() == FaultEventModel.Group.HOST_READ
            || step.group() == FaultEventModel.Group.JOB;
    boolean dropped = before.standing().report().asks() && !now.standing().report().asks();
    return byJob && dropped
        ? List.of("S7 a job replaced the open " + before.standing().report())
        : List.of();
  }
}
