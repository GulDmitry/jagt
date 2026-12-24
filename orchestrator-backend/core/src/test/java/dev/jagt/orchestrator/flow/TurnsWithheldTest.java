package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.flow.session.StopHold;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.master.MasterMode;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.Turn.Holder;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class TurnsWithheldTest {

  private static final Facts WITHHELD =
      Facts.defaults()
          .withDelivery(Facts.Delivery.defaults().withHasReviewRequest(true).withChecksGreen(true))
          .withHold(Facts.Hold.defaults().withDeployWithheld(true));

  @Test
  @Tag("scenario:deploy-on-approval/an-approved-task-whose-deploy-is-withheld")
  void approvedTaskIsTheHumansWhereTheMasterWouldDeployItWhileDeployIsWithheld() {
    Holder holder =
        Turns.next(
            TaskStatus.APPROVED,
            AgentReport.PLAIN,
            StopHold.NONE,
            Map.of(),
            new Arbiter.Profile(MasterMode.ACT, Set.of()),
            WITHHELD);

    assertThat(holder).isEqualTo(Holder.Fixed.HUMAN);
  }

  @Test
  void approvedTaskStaysTheMastersWhereNothingIsWithheld() {
    Holder holder =
        Turns.next(
            TaskStatus.APPROVED,
            AgentReport.PLAIN,
            StopHold.NONE,
            Map.of(),
            new Arbiter.Profile(MasterMode.ACT, Set.of()),
            WITHHELD.withHold(Facts.Hold.defaults()));

    assertThat(holder).isEqualTo(Holder.Fixed.ARBITER);
  }
}
