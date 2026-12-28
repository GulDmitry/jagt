package dev.jagt.orchestrator.service.master;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.observe.Writing;
import java.util.Map;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;

/** The commits each round of a task was read over, kept beside what its rounds settled. */
@Service
public class ReviewedRounds {

  /** Records the commits the task's current round was read over; a round read again keeps one. */
  public synchronized Writing reviewed(TaskState task, Map<String, String> heads) {
    long round = task.work().turnOrNone().id();
    SettledRounds before = DecisionRounds.read(task);
    return DecisionRounds.write(
        task,
        before.withReviewed(
            DecisionRounds.last(
                Stream.concat(
                        before.reviewed().stream().filter(then -> then.round() != round),
                        Stream.of(new RoundHeads(round, heads)))
                    .toList())));
  }

  /**
   * The commits the newest round before the current one was read over; none where no earlier round
   * was.
   */
  public synchronized Map<String, String> judgedHeads(TaskState task) {
    long round = task.work().turnOrNone().id();
    return DecisionRounds.read(task).reviewed().stream()
        .filter(then -> then.round() < round)
        .reduce((_, newest) -> newest)
        .map(RoundHeads::heads)
        .orElse(Map.of());
  }
}
