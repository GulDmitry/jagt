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
import net.jqwik.api.Arbitrary;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;
import net.jqwik.api.Tag;

class TurnsMineProperties {

  private static final Map<TaskStatus, Set<String>> RIGHTS =
      Map.of(
          TaskStatus.PLAN_PENDING, Set.of("plan", "replan"),
          TaskStatus.REVIEW_PENDING, Set.of("review", "ship"),
          TaskStatus.APPROVED, Set.of("deploy", "approve"),
          TaskStatus.REVERTED, Set.of("revert", "replan"));

  @Tag("scenario:attention/a-status-no-right-names")
  @Property
  void humanHoldsOnlyStatusWhoseRightMineKeeps(
      @ForAll TaskStatus status, @ForAll("mines") Set<String> mine) {
    Holder holder =
        Turns.next(
            status,
            AgentReport.PLAIN,
            StopHold.NONE,
            Map.of(),
            new Arbiter.Profile(MasterMode.ACT, mine),
            Facts.defaults());

    assertThat(
            holder != Holder.Fixed.HUMAN
                || RIGHTS.getOrDefault(status, Set.of()).stream().anyMatch(mine::contains))
        .as("%s held by the human with mine %s", status, mine)
        .isTrue();
  }

  @Tag("scenario:attention/a-status-no-right-names")
  @Property
  void nobodyHoldsOnlyFinishedStatusOrOneThatStopsUnowned(
      @ForAll TaskStatus status, @ForAll("mines") Set<String> mine) {
    Arbiter.Profile acts = new Arbiter.Profile(MasterMode.ACT, mine);

    Holder holder =
        Turns.next(status, AgentReport.PLAIN, StopHold.NONE, Map.of(), acts, Facts.defaults());

    assertThat(
            holder != Holder.Fixed.NOBODY
                || status == TaskStatus.DEPLOYED
                || status == TaskStatus.DONE
                || Turns.unowned(status, acts).isPresent())
        .as("%s held by nobody with mine %s", status, mine)
        .isTrue();
  }

  @Provide
  Arbitrary<Set<String>> mines() {
    return MineArbitraries.mines();
  }
}
