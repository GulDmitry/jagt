package dev.jagt.orchestrator.job.deploy;

import static dev.jagt.orchestrator.job.TestDeployedTaskBuilder.deployedTask;
import static dev.jagt.orchestrator.job.deploy.TestDeployPipelinesBuilder.deployPipelines;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.port.codehost.CommitPipeline;
import dev.jagt.orchestrator.service.RedCauses;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Conflict;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mockito;

class DeployPipelinesRedTest {

  private static final String REMOTE = "https://git.example.invalid/shop/web.git";
  private static final String SHA = "0123456789abcdef";
  private static final Instant NOW = Instant.parse("2026-10-29T12:00:00Z");

  private final CodeHost pipelines = Mockito.mock(CodeHost.class);
  private final RedCauses causes = Mockito.mock(RedCauses.class);
  private final DeployFixWorktrees fixes = Mockito.mock(DeployFixWorktrees.class);
  private final DeployPipelines deploys =
      deployPipelines()
          .build(
              pipelines, causes, fixes, stateService().build(), Clock.fixed(NOW, ZoneOffset.UTC));
  private final TaskState redConflict =
      deployedTask()
          .withStatus(TaskStatus.DEPLOY_CONFLICT)
          .withTargets(
              List.of(
                  Deployment.Target.of("shop", "dev")
                      .withMerge(SHA)
                      .withConflict(Conflict.of(Deployment.Cause.RED_PIPELINE, 1))))
          .withOpen(0)
          .build();

  static Stream<Arguments> readsAfterThePush() {
    return Stream.of(
        Arguments.arguments(
            9,
            new DeployPipelines.Reading(
                DeployPipelines.Kind.WAITING,
                "shop 01234567: pipeline not started",
                "",
                "",
                List.of())),
        Arguments.arguments(
            10,
            new DeployPipelines.Reading(DeployPipelines.Kind.GREEN, "", "", "", List.of("shop"))));
  }

  @Nested
  class RedPipelineConflict {

    @ParameterizedTest
    @CsvSource({"success,true", "failed,false", "running,false", "none,false"})
    void redPipelineConflictIsDisprovedOnlyByGreenPipelineOnTheDeployBranchSinceItsCommit(
        String status, boolean disproved) {
      Mockito.when(pipelines.onBranchSince("shop", REMOTE, "dev", SHA))
          .thenReturn(new Answer<>(Optional.of(new CommitPipeline(status, "")), TokenUsage.NONE));

      assertThat(deploys.redConflictDisproved(redConflict)).isEqualTo(disproved);
    }

    @Test
    void redPipelineConflictInTwoRepositoriesStandsWhileOneOfThemIsStillRed() {
      Mockito.when(pipelines.onBranchSince("shop", REMOTE, "dev", SHA))
          .thenReturn(
              new Answer<>(Optional.of(new CommitPipeline("success", "")), TokenUsage.NONE));
      Mockito.when(pipelines.onBranchSince("api", REMOTE, "dev", SHA))
          .thenReturn(new Answer<>(Optional.of(new CommitPipeline("failed", "")), TokenUsage.NONE));
      TaskState inTwo =
          deployedTask()
              .withRepos(
                  List.of(
                      new TaskRepo("shop", "/wt", REMOTE, null),
                      new TaskRepo("api", "/wt2", REMOTE, null)))
              .withStatus(TaskStatus.DEPLOY_CONFLICT)
              .withTargets(
                  List.of(
                      Deployment.Target.of("shop", "dev")
                          .withMerge(SHA)
                          .withConflict(Conflict.of(Deployment.Cause.RED_PIPELINE, 1)),
                      Deployment.Target.of("api", "dev")
                          .withMerge(SHA)
                          .withConflict(Conflict.of(Deployment.Cause.RED_PIPELINE, 1))))
              .withOpen(0)
              .build();

      assertThat(deploys.redConflictDisproved(inTwo)).isFalse();
    }

    @Test
    void redPipelineConflictStandsWhereTheDeployBranchCannotBeRead() {
      Mockito.when(pipelines.onBranchSince("shop", REMOTE, "dev", SHA))
          .thenReturn(Answer.failed(TokenUsage.NONE, "HTTP 500"));

      assertThat(deploys.redConflictDisproved(redConflict)).isFalse();
    }

    @Test
    void redPipelineConflictOfRepositoryWithNoRemoteStands() {
      TaskState noRemote =
          deployedTask()
              .withRepos(List.of(new TaskRepo("shop", "/wt", null, null)))
              .withStatus(TaskStatus.DEPLOY_CONFLICT)
              .withTargets(
                  List.of(
                      Deployment.Target.of("shop", "dev")
                          .withMerge(SHA)
                          .withConflict(Conflict.of(Deployment.Cause.RED_PIPELINE, 1))))
              .withOpen(0)
              .build();

      assertThat(deploys.redConflictDisproved(noRemote)).isFalse();

      Mockito.verifyNoInteractions(pipelines);
    }

    @Test
    void redPipelineConflictOfRepositoryTheTaskNoLongerHoldsIsDisproved() {
      TaskState left =
          deployedTask()
              .withStatus(TaskStatus.DEPLOY_CONFLICT)
              .withTargets(
                  List.of(
                      Deployment.Target.of("api", "dev")
                          .withMerge(SHA)
                          .withConflict(Conflict.of(Deployment.Cause.RED_PIPELINE, 1)),
                      Deployment.Target.of("shop", "dev").withMerge(SHA)))
              .withOpen(0)
              .build();

      assertThat(deploys.redConflictDisproved(left)).isTrue();

      Mockito.verifyNoInteractions(pipelines);
    }

    @Test
    void mergeConflictIsNeverReadAgainstThePipelines() {
      TaskState conflicted =
          deployedTask()
              .withStatus(TaskStatus.DEPLOY_CONFLICT)
              .withTargets(
                  List.of(
                      Deployment.Target.of("shop", "dev")
                          .withMerge(SHA)
                          .withConflict(Conflict.of(Deployment.Cause.MERGE, 1))))
              .withOpen(0)
              .build();

      assertThat(deploys.redConflictDisproved(conflicted)).isFalse();

      Mockito.verifyNoInteractions(pipelines);
    }
  }
}
