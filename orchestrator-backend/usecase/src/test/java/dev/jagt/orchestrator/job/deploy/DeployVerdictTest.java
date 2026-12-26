package dev.jagt.orchestrator.job.deploy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.jagt.orchestrator.job.deploy.DeployVerdict.State;
import dev.jagt.orchestrator.port.codehost.CommitPipeline;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@Tag("scenario:deploy-check/the-newest-containing-pipeline-is-still-red")
@Tag("scenario:deploy-check/a-later-green-exists-before-the-re-run")
class DeployVerdictTest {

  @ParameterizedTest
  @CsvSource({"success,GREEN", "failed,RED", "running,PENDING", "none,PENDING", "unknown,PENDING"})
  void aSinglePipelineStandsAsItsHostWordSaysIt(String status, State expected) {
    List<Reading<CommitPipeline>> holding =
        List.of(new Reading.Read<>(new CommitPipeline(status, "")));

    assertThat(DeployVerdict.over(holding).state()).isEqualTo(expected);
  }

  @ParameterizedTest
  @CsvSource({
    "failed,success,GREEN",
    "failed,running,RED",
    "failed,failed,RED",
    "success,failed,RED",
    "success,running,PENDING",
    "running,success,PENDING"
  })
  void twoPipelinesHoldingTheCommitStandAsOne(String own, String later, State expected) {
    List<Reading<CommitPipeline>> holding =
        List.of(
            new Reading.Read<>(new CommitPipeline(own, "")),
            new Reading.Read<>(new CommitPipeline(later, "")));

    assertThat(DeployVerdict.over(holding).state()).isEqualTo(expected);
  }

  @Test
  void aPipelineThatCannotBeReadIsUnreadable() {
    List<Reading<CommitPipeline>> holding =
        List.of(new Reading.Unreadable<>(Observation.Cause.FAILED));

    assertThat(DeployVerdict.over(holding).state()).isEqualTo(State.UNREADABLE);
  }

  @Test
  void aRefusedCredentialIsUnreadable() {
    List<Reading<CommitPipeline>> holding = List.of(new Reading.Refused<>("gitlab"));

    assertThat(DeployVerdict.over(holding).state()).isEqualTo(State.UNREADABLE);
  }

  @Test
  void aRedOwnStaysRedWhenTheLaterCannotBeRead() {
    List<Reading<CommitPipeline>> holding =
        List.of(
            new Reading.Read<>(new CommitPipeline("failed", "")),
            new Reading.Unreadable<>(Observation.Cause.UNREACHED));

    assertThat(DeployVerdict.over(holding).state()).isEqualTo(State.RED);
  }

  @Test
  void standingIsTheRedPipelineHoldingTheDeploy() {
    Reading<CommitPipeline> red = new Reading.Read<>(new CommitPipeline("failed", "ci/1"));

    assertThat(DeployVerdict.over(List.of(red)).standing()).isSameAs(red);
  }

  @Test
  void standingIsTheLaterGreenWhenItSupersedesTheRedOwn() {
    Reading<CommitPipeline> green = new Reading.Read<>(new CommitPipeline("success", "ci/2"));
    List<Reading<CommitPipeline>> holding =
        List.of(new Reading.Read<>(new CommitPipeline("failed", "ci/1")), green);

    assertThat(DeployVerdict.over(holding).standing()).isSameAs(green);
  }

  @Test
  void noPipelineHoldingTheCommitIsRefused() {
    List<Reading<CommitPipeline>> none = List.of();

    assertThatThrownBy(() -> DeployVerdict.over(none)).isInstanceOf(IllegalArgumentException.class);
  }
}
