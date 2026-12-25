package dev.jagt.orchestrator.flow.session;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.session.Session;
import org.junit.jupiter.api.Test;

class SessionSignWorkStartedTest {

  private static final Session.Halt GONE_AT_2000 =
      new Session.Halt(Session.Halt.Kind.GONE, 2_000, "exit");

  @Test
  void changesNothingWhenStampedBeforeStandingHalt() {
    Session gone = Session.defaults().withHalt(GONE_AT_2000).withMovedAt(2_000);

    Session after = new SessionSign.WorkStarted().applyTo(gone, 1_000);

    assertThat(after).isEqualTo(gone);
  }

  @Test
  void clearsHaltOfEarlierInstantAndStampsTheStart() {
    Session gone = Session.defaults().withHalt(GONE_AT_2000).withMovedAt(2_000);

    Session after = new SessionSign.WorkStarted().applyTo(gone, 3_000);

    assertThat(after.halt()).isNull();
    assertThat(after.workStartedAt()).isEqualTo(3_000);
    assertThat(after.movedAt()).isEqualTo(3_000);
  }

  @Test
  void keepsAnEndOfTheSameInstantButStampsTheStart() {
    Session gone = Session.defaults().withHalt(GONE_AT_2000).withMovedAt(2_000);

    Session after = new SessionSign.WorkStarted().applyTo(gone, 2_000);

    assertThat(after.halt()).isEqualTo(GONE_AT_2000);
    assertThat(after.workStartedAt()).isEqualTo(2_000);
  }

  @Test
  void endsFailureOfTheSameInstant() {
    Session failed =
        Session.defaults()
            .withHalt(new Session.Halt(Session.Halt.Kind.FAILED, 2_000, "overloaded"))
            .withMovedAt(2_000);

    Session after = new SessionSign.WorkStarted().applyTo(failed, 2_000);

    assertThat(after.halt()).isNull();
  }
}
