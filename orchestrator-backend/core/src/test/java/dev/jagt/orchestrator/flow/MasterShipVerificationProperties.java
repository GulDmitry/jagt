package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.Example;
import net.jqwik.api.ForAll;
import net.jqwik.api.GenerationMode;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;
import net.jqwik.api.Tag;

@Tag("scenario:master/what-it-presses-in-act")
class MasterShipVerificationProperties {

  private static final FlowRules RULES = new FlowRules(new TaskChart(Composition.builtIn()));

  @Provide
  Arbitrary<ActionOrigin> humans() {
    return Arbitraries.of(ActionOrigin.BOARD, ActionOrigin.PALETTE);
  }

  @Provide
  Arbitrary<ActionOrigin> others() {
    return Arbitraries.of(ActionOrigin.values()).filter(origin -> origin != ActionOrigin.MASTER);
  }

  @Property(generation = GenerationMode.EXHAUSTIVE)
  void masterShipIsNeverOfferedWhileVerificationIsOwed(@ForAll TaskStatus status) {
    boolean owing = RULES.redirects().contains(status);

    assertThat(
            owing && RULES.allows(status, TaskAction.SHIP, Facts.defaults(), ActionOrigin.MASTER))
        .isFalse();
  }

  @Property(generation = GenerationMode.EXHAUSTIVE)
  void humanShipIsNeverRefusedForOwingVerification(@ForAll("humans") ActionOrigin human) {
    assertThat(RULES.allows(TaskStatus.VERIFYING, TaskAction.SHIP, Facts.defaults(), human))
        .isTrue();
  }

  @Property(generation = GenerationMode.EXHAUSTIVE)
  void everyOriginButTheMasterKeepsItsShipWhileVerificationIsOwed(
      @ForAll("others") ActionOrigin origin) {
    assertThat(RULES.declined(TaskStatus.VERIFYING, TaskAction.SHIP, Facts.defaults(), origin))
        .isEmpty();
  }

  @Example
  void masterShipIsDeclinedNamingTheVerificationRun() {
    assertThat(
            RULES.declined(
                TaskStatus.VERIFYING, TaskAction.SHIP, Facts.defaults(), ActionOrigin.MASTER))
        .hasValueSatisfying(decline ->
            assertThat(decline.why())
                .isEqualTo("the verification run has not passed — wait for it before shipping"));
  }

  @Example
  void masterShipIsNotDeclinedOnceVerificationPassed() {
    assertThat(
            RULES.declined(
                TaskStatus.REVIEW_PENDING, TaskAction.SHIP, Facts.defaults(), ActionOrigin.MASTER))
        .isEmpty();
  }

  @Example
  void masterShipIsOfferedOnceVerificationPassed() {
    assertThat(
            RULES.allows(
                TaskStatus.REVIEW_PENDING, TaskAction.SHIP, Facts.defaults(), ActionOrigin.MASTER))
        .isTrue();
  }
}
