package dev.jagt.orchestrator.service.master;

import dev.jagt.orchestrator.port.assistant.RoundReviewer;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Judgement;
import dev.jagt.orchestrator.port.host.Processes;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/** The roles' reads of one round, run side by side. */
final class RoleReads {

  private RoleReads() {}

  static List<Judgement> ask(
      ChargedReviews reviews, String taskId, List<RoundReviewer.Round> rounds)
      throws InterruptedException {
    List<Judgement> judgements = new ArrayList<>();
    try (var threads = Executors.newVirtualThreadPerTaskExecutor()) {
      // Started together, every role writes the round to the cache; after the first, the rest
      // read it.
      judgements.add(read(threads.submit(() -> reviews.review(taskId, rounds.getFirst()))));
      List<Future<Judgement>> asked =
          rounds.stream()
              .skip(1)
              .map(next -> threads.submit(() -> reviews.review(taskId, next)))
              .toList();
      for (Future<Judgement> answer : asked) {
        judgements.add(read(answer));
      }
    }
    return judgements;
  }

  private static Judgement read(Future<Judgement> answer) throws InterruptedException {
    try {
      return answer.get();
    } catch (ExecutionException thrown) {
      return settled(thrown);
    }
  }

  private static Judgement settled(ExecutionException thrown) {
    if (thrown.getCause() instanceof Processes.Stopped unjudged) {
      throw unjudged;
    }
    return Judgement.failed("the review threw " + thrown.getCause());
  }
}
