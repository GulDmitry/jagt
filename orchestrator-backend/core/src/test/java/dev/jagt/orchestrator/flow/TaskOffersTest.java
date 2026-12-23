package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TaskOffersTest {

  private final FlowRules rules = new FlowRules(new TaskChart(Composition.builtIn()));

  @ParameterizedTest
  @CsvSource({
    "REVIEWED,true,false",
    "APPROVED,true,true",
    "REVIEWED,false,true",
    "APPROVED,false,true"
  })
  void offersDeployOnReviewedRequestOnlyWhereNoApprovalIsRequired(
      TaskStatus status, boolean requireApproval, boolean offered) {
    Facts facts =
        Facts.defaults()
            .withDelivery(
                Facts.Delivery.defaults().withHasReviewRequest(true).withChecksGreen(true))
            .withReach(Facts.Reach.defaults().withRequireApproval(requireApproval));

    assertThat(rules.allows(status, TaskAction.DEPLOY, facts)).isEqualTo(offered);
  }

  @ParameterizedTest
  @CsvSource({
    "REVIEWED,true,false",
    "APPROVED,true,false",
    "REVIEWED,false,true",
    "APPROVED,false,true"
  })
  void offersDeployOnlyWhileAnOpenRequestNamesOneDeployBranch(
      TaskStatus status, boolean undeployable, boolean offered) {
    Facts facts =
        Facts.defaults()
            .withDelivery(
                Facts.Delivery.defaults().withHasReviewRequest(true).withChecksGreen(true))
            .withReach(Facts.Reach.defaults().withUndeployable(undeployable));

    assertThat(rules.allows(status, TaskAction.DEPLOY, facts)).isEqualTo(offered);
  }

  @ParameterizedTest
  @CsvSource({"REVIEWED", "APPROVED"})
  void offersNoDeployWhileTheChecksAreNotGreenOnTheHead(TaskStatus status) {
    Facts facts =
        Facts.defaults().withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true));

    assertThat(rules.allows(status, TaskAction.DEPLOY, facts)).isFalse();
  }

  @ParameterizedTest
  @CsvSource({"REVIEWED", "APPROVED"})
  void offersDeployOnRequestWhoseHostListsNoPipeline(TaskStatus status) {
    TaskState task =
        TaskStateBuilder.of("demo", "/wt", status)
            .repos(List.of(TaskRepo.of("demo", "/wt").withMrUrl("http://mr/1")))
            .build()
            .withChecks(c -> c.toBuilder().pipelineStatus("none").build());

    assertThat(rules.allows(status, TaskAction.DEPLOY, Facts.projected(task))).isTrue();
  }

  @ParameterizedTest
  @CsvSource({"IN_PROGRESS,true,true", "IN_PROGRESS,false,false", "REVIEWED,false,false"})
  void offersFocusOnlyWhereTerminalIsChosen(TaskStatus status, boolean terminal, boolean offered) {
    Facts facts =
        Facts.defaults().withReach(Facts.Reach.defaults().withHost(new Facts.Host(terminal, true)));

    assertThat(rules.allows(status, TaskAction.FOCUS, facts)).isEqualTo(offered);
  }

  @ParameterizedTest
  @CsvSource({"IN_PROGRESS,true,true", "IN_PROGRESS,false,false", "REVIEWED,false,false"})
  void offersDiffOnlyWhereAnEditorIsChosen(TaskStatus status, boolean editor, boolean offered) {
    Facts facts =
        Facts.defaults().withReach(Facts.Reach.defaults().withHost(new Facts.Host(true, editor)));

    assertThat(rules.allows(status, TaskAction.DIFF, facts)).isEqualTo(offered);
  }
}
