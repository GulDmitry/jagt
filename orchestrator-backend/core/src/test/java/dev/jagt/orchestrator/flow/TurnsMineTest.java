package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.flow.session.StopHold;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.master.MasterMode;
import dev.jagt.orchestrator.task.master.MasterRight;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.Turn.Holder;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TurnsMineTest {

  @Tag("scenario:attention/a-status-no-right-names")
  @ParameterizedTest
  @CsvSource({
    "CI_FAILED, ACT, answer, SESSION",
    "CI_FAILED, JUDGE, answer, HUMAN",
    "DEPLOY_CONFLICT, ACT, answer, SESSION",
    "DEPLOY_CONFLICT, JUDGE, answer, HUMAN",
    "REVERTED, ACT, replan, HUMAN",
    "REVERTED, ACT, revert, HUMAN",
    "REVERTED, ACT, deploy, NOBODY",
    "REVERTED, JUDGE, deploy, HUMAN"
  })
  void statusGoesToWhoeverHoldsItsMoveUnderMine(
      TaskStatus status, MasterMode mode, String kept, Holder.Fixed expected) {
    Holder holder =
        Turns.next(
            status,
            AgentReport.PLAIN,
            StopHold.NONE,
            Map.of(),
            new Arbiter.Profile(mode, Set.of(kept)),
            Facts.defaults());

    assertThat(holder).isEqualTo(expected);
  }

  @Tag("scenario:attention/a-status-no-right-names")
  @Test
  void revertedTaskNamesReplanWhereNoOneHoldsIt() {
    assertThat(
            Turns.unowned(
                TaskStatus.REVERTED, new Arbiter.Profile(MasterMode.ACT, Set.of("deploy"))))
        .contains(MasterRight.REPLAN);
  }
}
