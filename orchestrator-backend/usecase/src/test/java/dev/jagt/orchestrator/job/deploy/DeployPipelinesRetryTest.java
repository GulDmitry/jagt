package dev.jagt.orchestrator.job.deploy;

import static dev.jagt.orchestrator.job.TestDeployedTaskBuilder.deployedTask;
import static dev.jagt.orchestrator.job.deploy.TestDeployPipelinesBuilder.deployPipelines;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.deploy.RedCause;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.port.codehost.CommitPipeline;
import dev.jagt.orchestrator.service.RedCauses;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;

class DeployPipelinesRetryTest {

  private static final String REMOTE = "https://git.example.invalid/shop/web.git";
  private static final String SHA = "0123456789abcdef";
  private static final String URL = "https://git.example.invalid/shop/web/-/pipelines/7";
  private static final Clock CLOCK =
      Clock.fixed(Instant.parse("2026-11-04T12:00:00Z"), ZoneOffset.UTC);

  @TempDir private Path root;

  private final CodeHost pipelines = Mockito.mock(CodeHost.class);
  private final RedCauses causes = Mockito.mock(RedCauses.class);
  private final DeployFixWorktrees fixes = Mockito.mock(DeployFixWorktrees.class);
  private StateService state;
  private DeployPipelines deploys;

  @BeforeEach
  void redOnTheCode() {
    state = stateService().withRoot(root).build();
    deploys = deployPipelines().build(pipelines, causes, fixes, state, CLOCK);
    Mockito.when(pipelines.onCommit("shop", REMOTE, SHA))
        .thenReturn(new Answer<>(Optional.of(new CommitPipeline("failed", URL)), TokenUsage.NONE));
    Mockito.when(causes.judgeDeploy("ABC-42", "shop", URL))
        .thenReturn(new RedCauses.Verdict(RedCause.CODE, false, "", Optional.empty()));
    Mockito.when(pipelines.onBranchSince("shop", REMOTE, "dev", SHA))
        .thenReturn(new Answer<>(Optional.of(new CommitPipeline("none", "")), TokenUsage.NONE));
  }

  static Stream<Arguments> redCommitsStandingOnLaterGreenPipeline() {
    return Stream.of(
        Arguments.arguments(
            "after its re-run",
            Deployment.Target.of("shop", "dev").withMerge(SHA).withRetried(SHA)),
        Arguments.arguments(
            "without re-running the red one", Deployment.Target.of("shop", "dev").withMerge(SHA)));
  }

  @Test
  void redPipelineIsReRunOnceBeforeItIsHandedBack() {
    state.putTask(
        "ABC-42",
        deployedTask()
            .withTargets(List.of(Deployment.Target.of("shop", "dev").withMerge(SHA)))
            .build());
    Mockito.when(pipelines.retryFailed("shop", URL))
        .thenReturn(new Answer<>(Optional.of("re-run"), TokenUsage.NONE));

    DeployPipelines.Reading reading = deploys.read("ABC-42", state.task("ABC-42").orElseThrow());

    assertThat(reading.kind()).isEqualTo(DeployPipelines.Kind.WAITING);
    Mockito.verify(fixes, Mockito.never())
        .open(ArgumentMatchers.any(), ArgumentMatchers.anyString(), ArgumentMatchers.anyString());
    assertThat(
            Objects.requireNonNull(state.task("ABC-42").orElseThrow().work().deployment())
                .targets()
                .getFirst()
                .retriedTip())
        .isTrue();
  }

  @Test
  void redPipelineThatFailedAgainAfterItsOneReRunIsHandedBackWithThePipelineToFix() {
    state.putTask(
        "ABC-42",
        deployedTask()
            .withTargets(
                List.of(Deployment.Target.of("shop", "dev").withMerge(SHA).withRetried(SHA)))
            .build());

    DeployPipelines.Reading reading = deploys.read("ABC-42", state.task("ABC-42").orElseThrow());

    assertThat(reading)
        .isEqualTo(
            new DeployPipelines.Reading(
                DeployPipelines.Kind.RED,
                "red pipeline on the deploy commit: shop 01234567",
                "shop",
                URL,
                List.of()));
    Mockito.verify(pipelines, Mockito.never())
        .retryFailed(ArgumentMatchers.anyString(), ArgumentMatchers.anyString());
  }

  @Test
  void redPipelineHandedBackNamesItsFailedJobAndItsCause() {
    state.putTask(
        "ABC-42",
        deployedTask()
            .withTargets(
                List.of(Deployment.Target.of("shop", "dev").withMerge(SHA).withRetried(SHA)))
            .build());
    Mockito.when(causes.judgeDeploy("ABC-42", "shop", URL))
        .thenReturn(
            new RedCauses.Verdict(
                RedCause.CODE, false, "", Optional.empty(), "verifyBuild (script_failure)"));

    DeployPipelines.Reading reading = deploys.read("ABC-42", state.task("ABC-42").orElseThrow());

    assertThat(reading.said())
        .isEqualTo(
            "red pipeline on the deploy commit: shop 01234567,"
                + " failed verifyBuild (script_failure)");
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("redCommitsStandingOnLaterGreenPipeline")
  void redDeployCommitStandsOnLaterGreenPipelineWithoutAnotherReRunOrFixWorktree(
      String situation, Deployment.Target target) {
    state.putTask("ABC-42", deployedTask().withTargets(List.of(target)).build());
    Mockito.when(pipelines.onBranchSince("shop", REMOTE, "dev", SHA))
        .thenReturn(
            new Answer<>(
                Optional.of(
                    new CommitPipeline(
                        "success", "https://git.example.invalid/shop/web/-/pipelines/9")),
                TokenUsage.NONE));

    DeployPipelines.Reading reading = deploys.read("ABC-42", state.task("ABC-42").orElseThrow());

    assertThat(reading.kind()).isEqualTo(DeployPipelines.Kind.GREEN);
    Mockito.verify(fixes, Mockito.never())
        .open(ArgumentMatchers.any(), ArgumentMatchers.anyString(), ArgumentMatchers.anyString());
    Mockito.verify(pipelines, Mockito.never())
        .retryFailed(ArgumentMatchers.anyString(), ArgumentMatchers.anyString());
  }

  @Test
  void redPipelineIsHandedBackAsItStandsWhereTheHostRefusesTheReRun() {
    state.putTask(
        "ABC-42",
        deployedTask()
            .withTargets(List.of(Deployment.Target.of("shop", "dev").withMerge(SHA)))
            .build());
    Mockito.when(pipelines.retryFailed("shop", URL))
        .thenReturn(Answer.failed(TokenUsage.NONE, "glab exited 1: 403"));

    DeployPipelines.Reading reading = deploys.read("ABC-42", state.task("ABC-42").orElseThrow());

    assertThat(reading.kind()).isEqualTo(DeployPipelines.Kind.RED);
  }

  @Test
  void redPipelineStaysOpenWhenTheWorktreeOfItsFixCannotBeOpened() {
    state.putTask(
        "ABC-42",
        deployedTask()
            .withTargets(
                List.of(Deployment.Target.of("shop", "dev").withMerge(SHA).withRetried(SHA)))
            .build());
    TaskState task = state.task("ABC-42").orElseThrow();
    Mockito.when(fixes.open(task, "ABC-42", "shop"))
        .thenReturn(Optional.of("the path holds another checkout"));

    DeployPipelines.Reading reading = deploys.read("ABC-42", task);

    assertThat(reading.kind()).isEqualTo(DeployPipelines.Kind.WAITING);
    assertThat(reading.said())
        .isEqualTo(
            "shop 01234567: pipeline red on the code, its deploy worktree not opened: the path"
                + " holds another checkout");
  }
}
