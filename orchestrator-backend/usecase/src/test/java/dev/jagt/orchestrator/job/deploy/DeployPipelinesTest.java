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
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Mockito;

class DeployPipelinesTest {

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
  private final TaskState deployed = deployedTask().build();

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

  @Test
  void deployStandsOnceThePipelineOnItsCommitIsGreen() {
    Mockito.when(pipelines.onCommit("shop", REMOTE, SHA))
        .thenReturn(
            new Answer<>(
                Optional.of(
                    new CommitPipeline(
                        "success", "https://git.example.invalid/shop/web/-/pipelines/7")),
                TokenUsage.NONE));

    DeployPipelines.Reading reading = deploys.read("ABC-42", deployed);

    assertThat(reading.kind()).isEqualTo(DeployPipelines.Kind.GREEN);
    Mockito.verify(causes).deployStands("ABC-42");
  }

  @Test
  void deployIsReadOnTheFixPushedAfterItsMergeNotOnTheMerge() {
    TaskState fixed =
        deployedTask()
            .withTargets(
                List.of(
                    Deployment.Target.of("shop", "dev").withMerge(SHA).withFix("f1x0123456789")))
            .build();
    Mockito.when(pipelines.onCommit("shop", REMOTE, "f1x0123456789"))
        .thenReturn(new Answer<>(Optional.of(new CommitPipeline("success", "")), TokenUsage.NONE));

    DeployPipelines.Reading reading = deploys.read("ABC-42", fixed);

    assertThat(reading.kind()).isEqualTo(DeployPipelines.Kind.GREEN);
  }

  @ParameterizedTest
  @MethodSource("readsAfterThePush")
  void hostListingNoPipelineIsWaitedOnOnlyWithinTheGraceAfterThePush(
      long minutes, DeployPipelines.Reading expected) {
    TaskState pushed =
        deployedTask()
            .withTargets(
                List.of(
                    Deployment.Target.of("shop", "dev")
                        .withMerge(SHA)
                        .withPushedAt(NOW.minusSeconds(minutes * 60).toEpochMilli())))
            .build();
    Mockito.when(pipelines.onCommit("shop", REMOTE, SHA))
        .thenReturn(new Answer<>(Optional.of(new CommitPipeline("none", "")), TokenUsage.NONE));

    DeployPipelines.Reading reading = deploys.read("ABC-42", pushed);

    assertThat(reading).isEqualTo(expected);
  }

  @Test
  void deployStandsWhenTheHostListsNoPipelineTenMinutesAfterThePushWhateverTheStatusSince() {
    TaskState pushed =
        TaskStateBuilder.of(null, null, TaskStatus.DEPLOYED)
            .repos(List.of(new TaskRepo("shop", "/wt", REMOTE, null)))
            .standing(sb -> sb.lastActiveAt(NOW.minusSeconds(60).toEpochMilli()))
            .work(wb ->
                wb.deployment(
                    Deployment.defaults()
                        .withTargets(
                            List.of(
                                Deployment.Target.of("shop", "dev")
                                    .withMerge(SHA)
                                    .withPushedAt(NOW.minusSeconds(11 * 60).toEpochMilli())))))
            .build();
    Mockito.when(pipelines.onCommit("shop", REMOTE, SHA))
        .thenReturn(new Answer<>(Optional.of(new CommitPipeline("none", "")), TokenUsage.NONE));

    DeployPipelines.Reading reading = deploys.read("ABC-42", pushed);

    assertThat(reading.kind()).isEqualTo(DeployPipelines.Kind.GREEN);
  }

  @Test
  void deployStandsWhereTheRepositoryHasNoCodeHostAddress() {
    Mockito.when(pipelines.onCommit("shop", REMOTE, SHA))
        .thenReturn(new Answer<>(Optional.of(CommitPipeline.unhosted()), TokenUsage.NONE));

    DeployPipelines.Reading reading = deploys.read("ABC-42", deployed);

    assertThat(reading.kind()).isEqualTo(DeployPipelines.Kind.GREEN);
  }

  @Test
  void deployStandsWhereNoRemoteWasRecordedForTheRepository() {
    TaskState unrecorded =
        deployedTask().withRepos(List.of(new TaskRepo("shop", "/wt", null, null))).build();

    DeployPipelines.Reading reading = deploys.read("ABC-42", unrecorded);

    assertThat(reading.kind()).isEqualTo(DeployPipelines.Kind.GREEN);
  }
}
