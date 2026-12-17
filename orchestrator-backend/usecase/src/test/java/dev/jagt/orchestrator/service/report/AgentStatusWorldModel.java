package dev.jagt.orchestrator.service.report;

import static dev.jagt.orchestrator.service.report.TestAgentStatusReportsBuilder.agentStatusReports;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.TestStateServiceBuilder;
import dev.jagt.orchestrator.service.session.LinkRefusals;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import java.nio.file.Path;

record AgentStatusWorldModel(
    WorktreeChanges worktreeChanges,
    ConfigService configService,
    StateService state,
    AgentStatusReports reports) {

  static AgentStatusWorldModel of(Path root) {
    WorktreeChanges worktreeChanges = mock(WorktreeChanges.class);
    ConfigService configService = mock(ConfigService.class);
    StateService state = TestStateServiceBuilder.stateService().withRoot(root).build();
    return new AgentStatusWorldModel(
        worktreeChanges,
        configService,
        state,
        agentStatusReports()
            .build(state, mock(LinkRefusals.class), worktreeChanges, configService));
  }
}
