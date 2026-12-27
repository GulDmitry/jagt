package dev.jagt.orchestrator.capability.stop;

import static dev.jagt.orchestrator.job.TestDeployedTaskBuilder.deployedTask;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.service.OriginContext;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Conflict;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class LiftRerunsRedDeployTest {

  private static final String PIPELINE = "https://git.example.invalid/shop/web/-/pipelines/7";

  @TempDir private Path root;

  private StateService state;
  private CodeHost codeHost;
  private LiftRerunsRedDeploy lifter;

  @BeforeEach
  void startsWithOneTaskHeldByRedDeployPipeline() {
    state = stateService().withRoot(root).build();
    codeHost = mock(CodeHost.class);
    lifter = new LiftRerunsRedDeploy(state, codeHost);
    state.putTask(
        "ABC-42",
        deployedTask()
            .withStatus(TaskStatus.DEPLOY_CONFLICT)
            .withTargets(
                List.of(
                    Deployment.Target.of("shop", "dev")
                        .withMerge("0123456789abcdef")
                        .withRedRead(PIPELINE)
                        .withConflict(Conflict.of(Deployment.Cause.RED_PIPELINE, 1))))
            .withOpen(0)
            .build());
  }

  @ParameterizedTest
  @EnumSource(
      value = ActionOrigin.class,
      names = {"BOARD", "PALETTE"})
  void rerunsTheFailedJobsOfTheDeployPipelineAndNamesItWhenHumanLifts(ActionOrigin human) {
    when(codeHost.retryFailed("shop", PIPELINE))
        .thenReturn(new Answer<>(Optional.of("retried"), TokenUsage.NONE));

    Outcome outcome =
        OriginContext.as(human, () -> lifter.around("ABC-42", () -> Outcome.ok("lift ABC-42")));

    verify(codeHost).retryFailed("shop", PIPELINE);
    assertThat(outcome.message()).isEqualTo("lift ABC-42; red deploy pipeline shop re-run");
  }

  @ParameterizedTest
  @EnumSource(
      value = ActionOrigin.class,
      names = {"MASTER", "JAGT", "MCP", "AUTO_REVIEW", "TRACKER"})
  void rerunsNothingWhereNoHumanLifts(ActionOrigin other) {
    Outcome outcome =
        OriginContext.as(other, () -> lifter.around("ABC-42", () -> Outcome.ok("lift ABC-42")));

    verify(codeHost, never()).retryFailed(anyString(), anyString());
    assertThat(outcome.message()).isEqualTo("lift ABC-42");
  }

  @ParameterizedTest
  @CsvSource({"DEPLOY_CONFLICT, MERGE", "DEPLOYED, RED_PIPELINE"})
  void rerunsNothingWhereTheDeployIsNeitherConflictNorRedPipeline(
      TaskStatus status, Deployment.Cause cause) {
    state.putTask(
        "ABC-42",
        deployedTask()
            .withStatus(status)
            .withTargets(
                List.of(
                    Deployment.Target.of("shop", "dev")
                        .withMerge("0123456789abcdef")
                        .withRedRead(PIPELINE)
                        .withConflict(Conflict.of(cause, 1))))
            .withOpen(0)
            .build());

    Outcome outcome =
        OriginContext.as(
            ActionOrigin.BOARD, () -> lifter.around("ABC-42", () -> Outcome.ok("lift ABC-42")));

    verify(codeHost, never()).retryFailed(anyString(), anyString());
    assertThat(outcome.message()).isEqualTo("lift ABC-42");
  }

  @Test
  void rerunsNothingWhereTheRedPipelineWasNeverRead() {
    state.putTask(
        "ABC-42",
        deployedTask()
            .withStatus(TaskStatus.DEPLOY_CONFLICT)
            .withTargets(
                List.of(
                    Deployment.Target.of("shop", "dev")
                        .withMerge("0123456789abcdef")
                        .withConflict(Conflict.of(Deployment.Cause.RED_PIPELINE, 1))))
            .withOpen(0)
            .build());

    String message =
        OriginContext.as(
                ActionOrigin.BOARD, () -> lifter.around("ABC-42", () -> Outcome.ok("lift ABC-42")))
            .message();

    verify(codeHost, never()).retryFailed(anyString(), anyString());
    assertThat(message).isEqualTo("lift ABC-42");
  }

  @Test
  void namesTheHostsRefusalWhereTheRerunIsRefused() {
    when(codeHost.retryFailed("shop", PIPELINE))
        .thenReturn(Answer.failed(TokenUsage.NONE, "HTTP 403"));

    Outcome outcome =
        OriginContext.as(
            ActionOrigin.BOARD, () -> lifter.around("ABC-42", () -> Outcome.ok("lift ABC-42")));

    assertThat(outcome.message())
        .isEqualTo("lift ABC-42; red deploy pipeline shop not re-run: HTTP 403");
  }
}
