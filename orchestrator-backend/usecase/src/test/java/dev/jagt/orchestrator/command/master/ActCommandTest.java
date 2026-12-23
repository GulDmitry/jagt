package dev.jagt.orchestrator.command.master;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.master.ActStops;
import dev.jagt.orchestrator.service.master.HandedRights;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ActCommandTest {

  private final ActStops actStops = mock(ActStops.class);
  private final HandedRights rights = mock(HandedRights.class);

  @Test
  void saysTheMasterPressesAgainOnceTheStopWasLifted() {
    when(actStops.lift()).thenReturn(true);

    String answer = new ActCommand(actStops, rights).run("");

    assertThat(answer)
        .isEqualTo("act restored: the Master presses again where `roles.master.mode` is act");
  }

  @Test
  void saysNothingWasStoppedWhereThereWasNoStopToLift() {
    when(actStops.lift()).thenReturn(false);

    String answer = new ActCommand(actStops, rights).run("");

    assertThat(answer).isEqualTo("act was not stopped");
  }

  @Test
  @Tag("scenario:master/a-plan-in-act")
  void handsOneRightOfOneTaskAndLeavesTheStopStandingWhereTaskAndRightAreNamed() {
    when(rights.run("ABC-42 replan")).thenReturn("replan on ABC-42 is the Master's.");

    String answer = new ActCommand(actStops, rights).run("ABC-42 replan");

    assertThat(answer).isEqualTo("replan on ABC-42 is the Master's.");
    verifyNoInteractions(actStops);
  }
}
