package dev.jagt.orchestrator.service.master;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.service.master.MasterReaction.Cause;
import dev.jagt.orchestrator.service.master.MasterReaction.Heard;
import dev.jagt.orchestrator.service.master.MasterReaction.Holder;
import dev.jagt.orchestrator.service.master.MasterReaction.Reaction;
import dev.jagt.orchestrator.service.master.MasterReaction.Stage;
import dev.jagt.orchestrator.service.master.MasterReaction.Standing;
import dev.jagt.orchestrator.service.master.MasterReaction.Withheld;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class MasterReactionVerdictTest {

  @ParameterizedTest
  @EnumSource(Stage.class)
  void returnsRoundOrPlanThatIsNotReadyToItsSession(Stage stage) {
    Holder keepsAll = new Holder(false, false, true, false);
    Standing fresh = new Standing(false, true, false, Withheld.NONE, 0);

    Reaction reaction = MasterReaction.react(Heard.NOT_READY, stage, keepsAll, fresh);

    assertThat(reaction).isEqualTo(new Reaction.Return(stage));
  }

  @Test
  @Tag("scenario:master/a-verdict-stands-over-ticks")
  void waitsOnNotReadyVerdictAlreadyReturned() {
    Holder mayAll = new Holder(true, true, false, true);
    Standing returned = new Standing(true, true, false, Withheld.NONE, 0);

    Reaction reaction = MasterReaction.react(Heard.NOT_READY, Stage.ROUND, mayAll, returned);

    assertThat(reaction).isEqualTo(new Reaction.Wait());
  }

  @Test
  void asksTheHumanWhenReviewerAsked() {
    Holder mayAll = new Holder(true, true, false, true);
    Standing fresh = new Standing(false, true, false, Withheld.NONE, 0);

    Reaction reaction = MasterReaction.react(Heard.QUESTION, Stage.ROUND, mayAll, fresh);

    assertThat(reaction).isEqualTo(new Reaction.Ask(false));
  }

  @Test
  void waitsOnQuestionAlreadyRelayed() {
    Holder mayAll = new Holder(true, true, false, true);
    Standing relayed = new Standing(true, true, false, Withheld.NONE, 0);

    Reaction reaction = MasterReaction.react(Heard.QUESTION, Stage.ROUND, mayAll, relayed);

    assertThat(reaction).isEqualTo(new Reaction.Wait());
  }

  @ParameterizedTest
  @EnumSource(Stage.class)
  void leavesUnreadVerdictToTheHumanWhateverTheMasterMayDo(Stage stage) {
    Holder mayAll = new Holder(true, true, false, true);
    Standing fresh = new Standing(false, true, false, Withheld.NONE, 0);

    Reaction reaction = MasterReaction.react(Heard.UNREAD, stage, mayAll, fresh);

    assertThat(reaction)
        .isEqualTo(new Reaction.LeaveToHuman(Cause.UNREAD_ROUND, "jagt could not read the round"));
  }

  @Test
  void waitsOnUnreadVerdictAlreadyRecorded() {
    Holder mayAll = new Holder(true, true, false, true);
    Standing recorded = new Standing(true, true, false, Withheld.NONE, 0);

    Reaction reaction = MasterReaction.react(Heard.UNREAD, Stage.PLAN, mayAll, recorded);

    assertThat(reaction).isEqualTo(new Reaction.Wait());
  }
}
