package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.master.Master;
import dev.jagt.orchestrator.task.master.MasterMode;
import dev.jagt.orchestrator.task.turn.Turn.Holder;
import java.time.Duration;
import java.util.Set;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ReconcilerReadRoundTest {

  @ParameterizedTest
  @CsvSource({"deploy, ARBITER", "ship, HUMAN"})
  void roundTheMasterReadIsItsOwnOnTheTickUnlessShipIsKept(String kept, Holder.Fixed expected) {
    TaskChart chart = new TaskChart(Composition.builtIn());
    TaskState read =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING)
            .work(wb -> wb.master(Master.defaults().withSeal("fingerprint", 0)))
            .build();
    Reconciler reconciler =
        new Reconciler(
            chart,
            new Arbiter.Profile(MasterMode.ACT, Set.of(kept)),
            Budgets.uniform(Duration.ofMinutes(1)));

    Holder holder = reconciler.holder(Stored.of(chart, read));

    assertThat(holder).isEqualTo(expected);
  }
}
