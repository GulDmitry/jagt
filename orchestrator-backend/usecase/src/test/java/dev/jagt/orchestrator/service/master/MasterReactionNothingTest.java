package dev.jagt.orchestrator.service.master;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.service.master.MasterReaction.Heard;
import dev.jagt.orchestrator.service.master.MasterReaction.Holder;
import dev.jagt.orchestrator.service.master.MasterReaction.Reaction;
import dev.jagt.orchestrator.service.master.MasterReaction.Stage;
import dev.jagt.orchestrator.service.master.MasterReaction.Standing;
import dev.jagt.orchestrator.service.master.MasterReaction.Withheld;
import org.junit.jupiter.api.Test;

class MasterReactionNothingTest {

  private static final Holder ALL = new Holder(true, true, false, true);

  @Test
  void asksThePanelToReadRoundNobodyJudged() {
    Standing fresh = new Standing(false, true, false, Withheld.NONE, 0);

    Reaction reaction = MasterReaction.react(Heard.NOTHING, Stage.ROUND, ALL, fresh);

    assertThat(reaction).isEqualTo(new Reaction.Ask(false));
  }

  @Test
  void waitsOnRoundTheMasterDoesNotRead() {
    Standing stopped = new Standing(false, false, false, Withheld.NONE, 0);

    Reaction reaction = MasterReaction.react(Heard.NOTHING, Stage.ROUND, ALL, stopped);

    assertThat(reaction).isEqualTo(new Reaction.Wait());
  }

  @Test
  void waitsOnRoundWhoseQuestionTheMasterAnswers() {
    Standing asking = new Standing(false, true, true, Withheld.NONE, 0);

    Reaction reaction = MasterReaction.react(Heard.NOTHING, Stage.ROUND, ALL, asking);

    assertThat(reaction).isEqualTo(new Reaction.Wait());
  }

  @Test
  void readsPlanWhoseHandBackCarriesQuestion() {
    Standing asking = new Standing(false, true, true, Withheld.NONE, 0);

    Reaction reaction = MasterReaction.react(Heard.NOTHING, Stage.PLAN, ALL, asking);

    assertThat(reaction).isEqualTo(new Reaction.Ask(false));
  }

  @Test
  void readsRoundWhoseQuestionTheHumanKeeps() {
    Standing asking = new Standing(false, true, true, Withheld.NONE, 0);
    Holder noAnswers = new Holder(true, true, false, false);

    Reaction reaction = MasterReaction.react(Heard.NOTHING, Stage.ROUND, noAnswers, asking);

    assertThat(reaction).isEqualTo(new Reaction.Ask(false));
  }

  @Test
  void waitsOnRoundAlreadyJudged() {
    Standing judged = new Standing(true, true, false, Withheld.NONE, 0);

    Reaction reaction = MasterReaction.react(Heard.NOTHING, Stage.ROUND, ALL, judged);

    assertThat(reaction).isEqualTo(new Reaction.Wait());
  }
}
