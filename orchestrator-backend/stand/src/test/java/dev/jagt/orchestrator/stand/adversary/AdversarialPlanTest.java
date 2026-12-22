package dev.jagt.orchestrator.stand.adversary;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.stand.Script;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class AdversarialPlanTest {

  @Test
  void spellsEachActAsSimulationEventsWithTickAfterIt() {
    AdversarialPlan plan =
        new AdversarialPlan(
            List.of(),
            List.of(
                new AdversarialPlan.Fault("launch", AdversarialAct.RETRY_CI, ""),
                new AdversarialPlan.Fault("ship", AdversarialAct.WRONG_STATUS, "REVIEW_PENDING"),
                new AdversarialPlan.Fault("fix", AdversarialAct.RESTART_JAGT, "")));

    assertThat(plan.schedule("deploys"))
        .matches(
            "adversarial-(\\d{1,3}) \\| \\1 \\| red, tick, green, tick, wrong-status, tick, "
                + "restart, tick, tick, tick \\| deploys");
  }

  @Test
  void takesTheSameSeedForTheSameActs() {
    List<AdversarialPlan.Fault> faults =
        List.of(
            new AdversarialPlan.Fault("ship", AdversarialAct.DIE, ""),
            new AdversarialPlan.Fault("fix", AdversarialAct.SKIP_REPORT, ""));

    assertThat(new AdversarialPlan(List.of(), faults).schedule("deploys"))
        .isEqualTo(new AdversarialPlan(List.of(), faults).schedule("deploys"));
  }

  @Test
  void addsOneEventToTheScriptForEachActMadeAroundTurn() {
    AdversarialPlan plan =
        new AdversarialPlan(
            List.of(),
            List.of(
                new AdversarialPlan.Fault("launch", AdversarialAct.SKIP_REPORT, ""),
                new AdversarialPlan.Fault("ship", AdversarialAct.DIE, ""),
                new AdversarialPlan.Fault("fix", AdversarialAct.RETRY_CI, ""),
                new AdversarialPlan.Fault("last", AdversarialAct.ANSWER_LATE, "")));

    assertThat(plan.script(Script.to("ABC-1", "DEPLOYED")).events()).hasSize(2);
  }

  @ParameterizedTest
  @CsvSource({
    "true,'',DEPLOYED,deploys",
    "true,CI_RED,DEPLOYED,deploys",
    "false,CI_RED,CI_FAILED,stops CI_RED",
    "false,'',CI_FAILED,stalls CI_FAILED"
  })
  void spellsTheOutcomeAsTheScheduleFileDoes(
      boolean deployed, String trigger, String status, String spelled) {
    assertThat(AdversarialPlan.outcomeOf(deployed, trigger, status)).isEqualTo(spelled);
  }
}
