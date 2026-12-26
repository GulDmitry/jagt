package dev.jagt.orchestrator.service.master;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.service.master.MasterReaction.Cause;
import dev.jagt.orchestrator.service.master.MasterReaction.Heard;
import dev.jagt.orchestrator.service.master.MasterReaction.Holder;
import dev.jagt.orchestrator.service.master.MasterReaction.Reaction;
import dev.jagt.orchestrator.service.master.MasterReaction.Stage;
import dev.jagt.orchestrator.service.master.MasterReaction.Standing;
import dev.jagt.orchestrator.service.master.MasterReaction.Withheld;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class MasterReactionReadyTest {

  private static final Holder ALL = new Holder(true, true, false, true);
  private static final Holder NONE = new Holder(false, false, false, false);
  private static final Standing FRESH = new Standing(false, true, false, Withheld.NONE, 0);
  private static final Standing SETTLED = new Standing(true, true, false, Withheld.NONE, 0);

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  void shipsReadyRoundAgainUntilItShipsWhereTheHumanGaveTheRight(boolean settled) {
    Standing standing = new Standing(settled, true, false, Withheld.NONE, 0);

    Reaction reaction = MasterReaction.react(Heard.READY, Stage.ROUND, ALL, standing);

    assertThat(reaction).isEqualTo(new Reaction.Press(Reaction.Verb.SHIP));
  }

  @Test
  void leavesReadyRoundToTheHumanWhereShipIsKept() {
    Reaction reaction = MasterReaction.react(Heard.READY, Stage.ROUND, NONE, FRESH);

    assertThat(reaction)
        .isEqualTo(new Reaction.LeaveToHuman(Cause.SHIP_KEPT, "shipping is the human's"));
  }

  @Test
  void waitsOnReadyRoundKeptForTheHumanWhenItsRecordStands() {
    Reaction reaction = MasterReaction.react(Heard.READY, Stage.ROUND, NONE, SETTLED);

    assertThat(reaction).isEqualTo(new Reaction.Wait());
  }

  @Test
  void approvesPlanThatHoldsWhereTheMasterMayAndTheGateIsOpen() {
    Reaction reaction = MasterReaction.react(Heard.READY, Stage.PLAN, ALL, FRESH);

    assertThat(reaction).isEqualTo(new Reaction.Press(Reaction.Verb.APPROVE_PLAN));
  }

  @Test
  void neverPressesPlanGateTheHumanKeeps() {
    Holder kept = new Holder(true, true, true, true);

    Reaction reaction = MasterReaction.react(Heard.READY, Stage.PLAN, kept, FRESH);

    assertThat(reaction).isInstanceOf(Reaction.LeaveToHuman.class);
  }

  @Test
  void leavesPlanToTheHumanWhenTheMasterMayNotApprove() {
    Holder noPlanRight = new Holder(true, false, false, true);

    Reaction reaction = MasterReaction.react(Heard.READY, Stage.PLAN, noPlanRight, FRESH);

    assertThat(reaction)
        .isEqualTo(
            new Reaction.LeaveToHuman(Cause.PLAN_KEPT, "the plan's approval is the human's"));
  }

  @Test
  void waitsOnPlanItAlreadyApprovedOrLeft() {
    Reaction reaction = MasterReaction.react(Heard.READY, Stage.PLAN, ALL, SETTLED);

    assertThat(reaction).isEqualTo(new Reaction.Wait());
  }
}
