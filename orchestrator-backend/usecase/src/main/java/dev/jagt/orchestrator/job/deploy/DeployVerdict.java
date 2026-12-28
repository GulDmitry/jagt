package dev.jagt.orchestrator.job.deploy;

import dev.jagt.orchestrator.flow.deploy.Pipeline;
import dev.jagt.orchestrator.port.codehost.CommitPipeline;
import dev.jagt.orchestrator.task.observe.Reading;
import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;

/**
 * The verdict of the pipelines holding one deploy commit, oldest first. A red one a later green
 * holds is not required. Of the rest, red outranks unreadable, unreadable outranks pending, and
 * green stands only when every required one is green.
 */
record DeployVerdict(State state, Reading<CommitPipeline> standing) {

  /** Declared in the order a state outranks another. */
  enum State {
    GREEN,
    PENDING,
    UNREADABLE,
    RED
  }

  static DeployVerdict over(List<Reading<CommitPipeline>> holding) {
    if (holding.isEmpty()) {
      throw new IllegalArgumentException("a deploy commit is held by at least one pipeline");
    }
    Reading<CommitPipeline> worst =
        IntStream.range(0, holding.size())
            .filter(at -> !supersededAt(holding, at))
            .mapToObj(holding::get)
            .max(Comparator.comparing(DeployVerdict::stateOf))
            .orElseThrow();
    return new DeployVerdict(stateOf(worst), worst);
  }

  private static boolean supersededAt(List<Reading<CommitPipeline>> holding, int at) {
    return stateOf(holding.get(at)) == State.RED
        && holding.subList(at + 1, holding.size()).stream()
            .anyMatch(later -> stateOf(later) == State.GREEN);
  }

  private static State stateOf(Reading<CommitPipeline> reading) {
    if (!(reading instanceof Reading.Read<CommitPipeline> read)) {
      return State.UNREADABLE;
    }
    return switch (Pipeline.of(read.value().status())) {
      case GREEN -> State.GREEN;
      case RED -> State.RED;
      case RUNNING, UNKNOWN, NONE -> State.PENDING;
    };
  }
}
