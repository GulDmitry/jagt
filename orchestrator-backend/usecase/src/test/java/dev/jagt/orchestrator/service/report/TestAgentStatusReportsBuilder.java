package dev.jagt.orchestrator.service.report;

import static dev.jagt.orchestrator.service.report.TestFlowReportsBuilder.flowReports;
import static dev.jagt.orchestrator.service.report.TestHandBackBuilder.handBack;
import static dev.jagt.orchestrator.service.report.TestMessageContextsBuilder.messageContexts;

import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.session.LinkRefusals;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.util.List;
import lombok.With;

@With
public record TestAgentStatusReportsBuilder() {

  public static TestAgentStatusReportsBuilder agentStatusReports() {
    return new TestAgentStatusReportsBuilder();
  }

  public TaskState openRequestTask() {
    return TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
        .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("https://host/mr/1")))
        .ticket(tb -> tb.alias("a1"))
        .build();
  }

  public AgentStatusReports build(
      StateService state,
      LinkRefusals refusals,
      WorktreeChanges worktreeChanges,
      ConfigService configService) {
    return new AgentStatusReports(
        state,
        refusals,
        flowReports().build(state),
        handBack().build(worktreeChanges, configService),
        messageContexts().build(state, configService));
  }
}
