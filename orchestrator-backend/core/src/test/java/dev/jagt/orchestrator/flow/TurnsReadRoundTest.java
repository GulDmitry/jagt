package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.flow.session.StopHold;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.master.Master;
import dev.jagt.orchestrator.task.master.MasterMode;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.Turn.Holder;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TurnsReadRoundTest {

  @ParameterizedTest
  @CsvSource({"deploy, ARBITER", "ship, HUMAN"})
  void roundTheMasterReadIsItsOwnUnlessShipIsKept(String kept, Holder.Fixed expected) {
    TaskState read =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING)
            .work(wb -> wb.master(Master.defaults().withSeal("fingerprint", 0)))
            .build();

    Holder holder =
        Turns.next(
            TaskStatus.REVIEW_PENDING,
            AgentReport.PLAIN,
            StopHold.NONE,
            Map.of(),
            new Arbiter.Profile(MasterMode.ACT, Set.of(kept)).at(read),
            Facts.defaults());

    assertThat(holder).isEqualTo(expected);
  }
}
