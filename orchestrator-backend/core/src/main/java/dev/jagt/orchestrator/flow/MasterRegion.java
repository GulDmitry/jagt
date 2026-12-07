package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.flow.role.MasterPhase;
import dev.jagt.orchestrator.flow.session.TurnKind;
import dev.jagt.statechart.RegionId;
import dev.jagt.statechart.StatechartBuilder;

record MasterRegion() implements RegionRole {

  static final RegionId<MasterPhase> REGION = new RegionId<>(Arbiter.ID, MasterPhase.class);

  @Override
  public String id() {
    return Arbiter.ID;
  }

  @Override
  public Kind kind() {
    return Kind.ARBITER;
  }

  @Override
  public void declareRegion(
      StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart, Landing landing) {
    chart.states().region(REGION, MasterPhase.STANDS_IN);
    chart.classes().addressed(TaskMove.MasterNoted.class, REGION);
    for (MasterPhase from : MasterPhase.values()) {
      for (MasterPhase to : MasterPhase.values()) {
        ChartRegions.regionEdge(
            chart,
            REGION,
            from,
            "noted, " + to + " after",
            ChartRegions.takes(
                TaskMove.MasterNoted.class,
                move -> move instanceof TaskMove.MasterNoted noted && noted.after() == to),
            MasterRegion::notesMaster,
            to);
      }
    }
  }

  private static TaskEffect notesMaster(TaskMove move) {
    return new TaskEffect.NotesMaster(((TaskMove.MasterNoted) move).note());
  }

  @Override
  public void declareBeneath(StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart) {}

  @Override
  public void declareTurnEdge(
      StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart, TurnKind from) {}

  @Override
  public void declareLifecycleEdge(StatechartBuilder<TaskMove, ChartFacts, TaskEffect> chart) {}
}
