package dev.jagt.orchestrator.service.master;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.service.master.MasterReaction.Heard;
import dev.jagt.orchestrator.service.master.MasterReaction.Holder;
import dev.jagt.orchestrator.service.master.MasterReaction.Reaction;
import dev.jagt.orchestrator.service.master.MasterReaction.Stage;
import dev.jagt.orchestrator.service.master.MasterReaction.Standing;
import dev.jagt.orchestrator.service.master.MasterReaction.Withheld;
import java.util.List;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;

class MasterReactionProperties {

  private static final Standing SETTLED = new Standing(true, true, false, Withheld.NONE, 0);

  @Property
  void standingVerdictActsAtMostOncePerRound(
      @ForAll("heard") Heard heard,
      @ForAll Stage stage,
      @ForAll("holders") Holder holder,
      @ForAll("shipOutcomes") List<Boolean> shipOutcomes) {
    Standing standing = new Standing(false, true, false, Withheld.NONE, 0);
    int acts = 0;
    boolean ended = false;

    for (boolean ships : shipOutcomes) {
      if (ended) {
        continue;
      }
      Reaction reaction = MasterReaction.react(heard, stage, holder, standing);
      if (reaction instanceof Reaction.Press press && press.verb() == Reaction.Verb.SHIP) {
        acts += ships ? 1 : 0;
        ended = ships;
      } else if (!(reaction instanceof Reaction.Wait)) {
        acts++;
        standing = SETTLED;
      }
    }

    assertThat(acts).isLessThanOrEqualTo(1);
  }

  @Property
  void humanKeptGateIsNeverPressedByTheMaster(
      @ForAll Heard heard,
      @ForAll Stage stage,
      @ForAll("holders") Holder holder,
      @ForAll boolean settled,
      @ForAll boolean readable) {
    Standing standing = new Standing(settled, readable, false, Withheld.NONE, 0);

    Reaction reaction = MasterReaction.react(heard, stage, holder, standing);

    boolean planPressed = reaction.equals(new Reaction.Press(Reaction.Verb.APPROVE_PLAN));
    boolean shipPressed = reaction.equals(new Reaction.Press(Reaction.Verb.SHIP));
    assertThat(planPressed && (holder.keepsPlanGate() || !holder.approvesPlan())).isFalse();
    assertThat(shipPressed && !holder.ships()).isFalse();
  }

  @Property
  void unreadableVerdictMovesNoStatus(
      @ForAll Stage stage,
      @ForAll("holders") Holder holder,
      @ForAll boolean settled,
      @ForAll boolean readable) {
    Standing standing = new Standing(settled, readable, false, Withheld.NONE, 0);

    Reaction reaction = MasterReaction.react(Heard.UNREAD, stage, holder, standing);

    assertThat(reaction).isInstanceOfAny(Reaction.LeaveToHuman.class, Reaction.Wait.class);
  }

  @Provide
  Arbitrary<Heard> heard() {
    return Arbitraries.of(Heard.class);
  }

  @Provide
  Arbitrary<Holder> holders() {
    return Arbitraries.of(true, false)
        .flatMap(ships ->
            Arbitraries.of(true, false)
                .flatMap(approves ->
                    Arbitraries.of(true, false)
                        .flatMap(keeps ->
                            Arbitraries.of(true, false)
                                .map(answers -> new Holder(ships, approves, keeps, answers)))));
  }

  @Provide
  Arbitrary<List<Boolean>> shipOutcomes() {
    return Arbitraries.of(true, false).list().ofMinSize(1).ofMaxSize(8);
  }
}
