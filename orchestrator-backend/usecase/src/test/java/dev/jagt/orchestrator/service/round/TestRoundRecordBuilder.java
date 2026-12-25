package dev.jagt.orchestrator.service.round;

import dev.jagt.orchestrator.flow.AppliedMove;
import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.Generation;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.flow.TaskReducer;
import dev.jagt.orchestrator.service.RedCauses;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import dev.jagt.orchestrator.testing.FakeClock;
import java.util.ArrayList;
import java.util.List;

public record TestRoundRecordBuilder() {

  public static TestRoundRecordBuilder roundRecord() {
    return new TestRoundRecordBuilder();
  }

  public Wired build(StateService stateService, RedCauses causes) {
    TaskState polling = TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING).build();
    List<AppliedMove> journal = new ArrayList<>();
    return new Wired(
        new RoundRecord(stateService, new FakeClock(), causes),
        new TaskReducer(
            new TaskChart(Composition.builtIn()), _ -> {}, _ -> {}, _ -> {}, journal::add),
        journal,
        polling,
        polling.withChecks(c -> c.toBuilder().pipelineStatus("failed").build()),
        new Reads(
            new ReviewFacts.Request(true, true, false, false, 0),
            new ReviewFacts.Request(true, false, false, false, 0),
            new ReviewFacts.Discussion(List.of(), List.of(), List.of(), 0),
            new Generation(Generation.Kind.HEAD, "")));
  }

  public record Wired(
      RoundRecord roundRecord,
      TaskReducer reducer,
      List<AppliedMove> journal,
      TaskState polling,
      TaskState failing,
      Reads reads) {}

  public record Reads(
      ReviewFacts.Request approved,
      ReviewFacts.Request open,
      ReviewFacts.Discussion noDiscussion,
      Generation readAt) {}
}
