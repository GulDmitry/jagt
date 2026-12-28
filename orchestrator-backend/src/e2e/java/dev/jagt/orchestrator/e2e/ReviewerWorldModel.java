package dev.jagt.orchestrator.e2e;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.assistant.RoundReviewer;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Judgement;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.service.assistant.Assistants;
import dev.jagt.orchestrator.task.observe.Billed;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import org.springframework.context.ApplicationContext;

final class ReviewerWorldModel {

  private final ApplicationContext context;
  private final PathsWorldModel paths;
  private final AgentWorldModel agent;
  private final AwaitsWorldModel awaits;

  ReviewerWorldModel(
      ApplicationContext context,
      PathsWorldModel paths,
      AgentWorldModel agent,
      AwaitsWorldModel awaits) {
    this.context = context;
    this.paths = paths;
    this.agent = agent;
    this.awaits = awaits;
  }

  void sweepsRound(ReviewFacts round) throws IOException, InterruptedException {
    when(context.getBean(Assistants.class).codeHost().readReview(paths.request()))
        .thenReturn(Billed.read(round, TokenUsage.NONE));
    HostThreadsWorldModel.theHostReadsRound(
        context.getBean(CodeHost.class), paths.request(), round);
    agent.act("sweep");
    awaits.awaitRun("reconcile");
  }

  void judges(Judgement judgement) {
    when(context.getBean(Assistants.class).reviewer().review(any()))
        .thenReturn(new Answer<>(Optional.of(judgement), TokenUsage.NONE));
  }

  List<String> reviewerPrompts() {
    return mockingDetails(context.getBean(Assistants.class).reviewer()).getInvocations().stream()
        .map(call -> call.<RoundReviewer.Round>getArgument(0).prompt())
        .toList();
  }

  boolean asked() {
    return !mockingDetails(context.getBean(Assistants.class).reviewer()).getInvocations().isEmpty();
  }
}
