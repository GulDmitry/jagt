package dev.jagt.orchestrator.job.deploy;

import static dev.jagt.orchestrator.job.TestDeployedTaskBuilder.deployedTask;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.port.codehost.CommitPipeline;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Conflict;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.observe.Reading;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mockito;

@Tag("scenario:deploy-check/a-later-green-exists-before-the-re-run")
class DeployHoldingsTest {

  private static final String REMOTE = "https://git.example.invalid/shop/web.git";
  private static final String SHA = "0123456789abcdef";

  private final CodeHost host = Mockito.mock(CodeHost.class);
  private final DeployHoldings holdings = new DeployHoldings(host);
  private final Deployment.Target landed = Deployment.Target.of("shop", "dev").withMerge(SHA);

  @Test
  void aGreenOwnPipelineStandsWithoutReadingTheDeployBranch() {
    Reading<CommitPipeline> green = new Reading.Read<>(new CommitPipeline("success", "ci/1"));
    Mockito.when(host.onCommit("shop", REMOTE, SHA)).thenReturn(green);

    assertThat(holdings.standing(landed, REMOTE)).isSameAs(green);
    Mockito.verify(host, Mockito.never()).onBranchSince("shop", REMOTE, "dev", SHA);
  }

  @Test
  void aLaterGreenStandsForTheRedOwnPipeline() {
    Reading<CommitPipeline> later = new Reading.Read<>(new CommitPipeline("success", "ci/2"));
    Mockito.when(host.onCommit("shop", REMOTE, SHA))
        .thenReturn(new Reading.Read<>(new CommitPipeline("failed", "ci/1")));
    Mockito.when(host.onBranchSince("shop", REMOTE, "dev", SHA)).thenReturn(later);

    assertThat(holdings.standing(landed, REMOTE)).isSameAs(later);
  }

  @Test
  void aRedOwnPipelineStandsWhenTheLaterOneRuns() {
    Reading<CommitPipeline> red = new Reading.Read<>(new CommitPipeline("failed", "ci/1"));
    Mockito.when(host.onCommit("shop", REMOTE, SHA)).thenReturn(red);
    Mockito.when(host.onBranchSince("shop", REMOTE, "dev", SHA))
        .thenReturn(new Reading.Read<>(new CommitPipeline("running", "ci/2")));

    assertThat(holdings.standing(landed, REMOTE)).isSameAs(red);
  }

  @ParameterizedTest
  @CsvSource({"success,true", "failed,false", "running,false"})
  void aRedConflictEndsOnlyOnGreenLaterPipeline(String status, boolean ended) {
    TaskState conflicted =
        deployedTask()
            .withStatus(TaskStatus.DEPLOY_CONFLICT)
            .withTargets(
                List.of(landed.withConflict(Conflict.of(Deployment.Cause.RED_PIPELINE, 1))))
            .withOpen(0)
            .build();
    Mockito.when(host.onBranchSince("shop", REMOTE, "dev", SHA))
        .thenReturn(new Reading.Read<>(new CommitPipeline(status, "")));

    assertThat(
            holdings.disproved(
                conflicted, conflicted.work().deploymentOrNone().targets().getFirst()))
        .isEqualTo(ended);
  }
}
