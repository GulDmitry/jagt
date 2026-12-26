package dev.jagt.orchestrator.job.conflict;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.DeployReports;
import dev.jagt.orchestrator.flow.Generation;
import dev.jagt.orchestrator.job.deploy.DeployPipelines;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class LaterGreenReadTest {

  @Test
  void conflictNoLaterGreenDisprovesStandsUntouched() {
    DeployPipelines pipelines = mock(DeployPipelines.class);
    DeployReports reports = mock(DeployReports.class);
    TaskState conflicted = TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOY_CONFLICT).build();
    when(pipelines.redConflictDisproved(conflicted)).thenReturn(false);

    ConflictRead.Result result =
        new LaterGreenRead(mock(ConfigService.class), pipelines, reports)
            .read("ABC-42", conflicted);

    assertThat(result.changed()).isFalse();
    verifyNoInteractions(reports);
  }

  @Test
  void recordsRedPipelineDisprovedOnTheDeployCommitTheLaterGreenWasReadAgainst() {
    DeployPipelines pipelines = mock(DeployPipelines.class);
    DeployReports reports = mock(DeployReports.class);
    ConfigService config = mock(ConfigService.class);
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of("proj", new ProjectConfig("/repo", "origin/main", "dev", List.of()))));
    TaskState conflicted = TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOY_CONFLICT).build();
    when(pipelines.redConflictDisproved(conflicted)).thenReturn(true);

    ConflictRead.Result result =
        new LaterGreenRead(config, pipelines, reports).read("ABC-42", conflicted);

    assertThat(result.changed()).isTrue();
    verify(reports)
        .deployRedDisproved(
            "ABC-42", new Generation(Generation.Kind.DEPLOY_COMMIT, ""), "deployed to dev");
  }
}
