package dev.jagt.orchestrator.service.report;

import static dev.jagt.orchestrator.service.TestAliasedTaskBuilder.aliasedTask;
import static dev.jagt.orchestrator.service.TestProjectConfigBuilder.projectConfig;
import static dev.jagt.orchestrator.service.report.TestAgentStatusReportsBuilder.agentStatusReports;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.review.ArbiterConfig;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.TestStateServiceBuilder;
import dev.jagt.orchestrator.service.session.LinkRefusals;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskStatus;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AgentStatusReportsReviewKeptTest {

  @TempDir private Path root;

  @Test
  @Tag("scenario:master/a-round-kept-for-you")
  void tellsTheSessionTheHumanReadsItsHandBackWhenMineKeepsReview() {
    ConfigService configService = mock(ConfigService.class);
    when(configService.project("proj")).thenReturn(projectConfig().build());
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withArbiter(new ArbiterConfig("act", null, null, List.of("review"), null)));
    StateService state = TestStateServiceBuilder.stateService().withRoot(root).build();
    state.putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.IN_PROGRESS).build());
    AgentStatusReports reports =
        agentStatusReports()
            .build(state, mock(LinkRefusals.class), mock(WorktreeChanges.class), configService);

    String answer = reports.report(TaskStatus.REVIEW_PENDING, "done", "ABC-1");

    assertThat(answer)
        .isEqualTo(
            "Task ABC-1 -> REVIEW_PENDING (done); the human (roles.master.mine keeps review)"
                + " reads this round next; end your turn");
  }
}
