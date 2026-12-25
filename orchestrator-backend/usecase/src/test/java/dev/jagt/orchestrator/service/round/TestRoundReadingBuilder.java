package dev.jagt.orchestrator.service.round;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.repo.MergedRequests;
import dev.jagt.orchestrator.service.repo.OwedRequests;
import dev.jagt.orchestrator.service.review.ReviewRound;
import dev.jagt.orchestrator.task.TaskProject;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.util.List;
import lombok.With;

@With
public record TestRoundReadingBuilder(String ticket) {

  public static TestRoundReadingBuilder roundReading() {
    return new TestRoundReadingBuilder("ABC-1");
  }

  public Wired build(
      StateService stateService,
      ReviewRound reviewReader,
      MergedRequests mergedRequests,
      OwedRequests owed,
      UnreadRounds unread) {
    return new Wired(
        new RoundReading(stateService, reviewReader, mergedRequests, owed, unread),
        TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
            .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("http://mr/1")))
            .ticket(tb -> tb.alias("a1"))
            .build(),
        new Projects(
            new TaskProject(ticket, "api"),
            new TaskProject(ticket, "web"),
            new TaskProject(ticket, "proj")));
  }

  public record Wired(RoundReading reading, TaskState oneRepository, Projects projects) {}

  public record Projects(TaskProject api, TaskProject web, TaskProject one) {}
}
