package dev.jagt.orchestrator.service.reach;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.port.reach.ReachNeed;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.turn.Step;
import java.util.List;
import org.junit.jupiter.api.Test;

class ReachHoldTest {

  private final ReachLedger ledger = new ReachLedger();
  private final ReachHold hold = new ReachHold(ledger);

  private final TaskState onHost =
      TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEWED)
          .repos(
              List.of(new TaskRepo("proj", "/wt", "https://git.example.test/team/app.git", null)))
          .build();
  private final ReachLost rejected =
      new ReachLost("gh", "git.example.test", List.of(), "token rejected");

  @Test
  void holdsShipWhileNeededReachOfTheTasksCodeHostStands() {
    ledger.lost(rejected);

    assertThat(hold.holding(onHost, Step.SHIP)).map(ReachLost::key).contains("gh@git.example.test");
  }

  @Test
  void holdsTaskOfTheProjectWhoseOwnCommandLostItsReach() {
    ledger.lost(new ReachLost("cmd", "proj", List.of(), "token rejected").withProject("proj"));

    assertThat(hold.holding(onHost, Step.DEPLOY)).isPresent();
  }

  @Test
  void holdsNothingWhileTheLostReachIsOptional() {
    ledger.lost(
        new ReachLost(
            "gh",
            "git.example.test",
            List.of(),
            "token rejected",
            0L,
            new ReachLost.Scope(ReachNeed.OPTIONAL, "", "")));

    assertThat(hold.holding(onHost, Step.SHIP)).isEmpty();
  }

  @Test
  void namesTheProjectOfTheTaskRepositoryOnTheLostHost() {
    assertThat(hold.projectOf(rejected, List.of(onHost))).contains("proj");
  }

  @Test
  void namesNoProjectWhenNoTaskRepositoryIsOnTheLostHost() {
    ReachLost other = new ReachLost("gh", "other.example.test", List.of(), "token rejected");

    assertThat(hold.projectOf(other, List.of(onHost))).isEmpty();
  }

  @Test
  void holdsNothingOfTaskOnAnotherHost() {
    ledger.lost(new ReachLost("gh", "other.example.test", List.of(), "token rejected"));

    assertThat(hold.holding(onHost, Step.SHIP)).isEmpty();
  }

  @Test
  void holdsNothingOfStepThatDoesNotGoThroughTheCodeHost() {
    ledger.lost(rejected);

    assertThat(hold.holding(onHost, Step.CONFLICT)).isEmpty();
  }

  @Test
  void holdsNothingOnceReadThroughTheSeamSucceeds() {
    ledger.lost(rejected);
    ledger.reached("gh", "git.example.test");

    assertThat(hold.holding(onHost, Step.SHIP)).isEmpty();
  }
}
