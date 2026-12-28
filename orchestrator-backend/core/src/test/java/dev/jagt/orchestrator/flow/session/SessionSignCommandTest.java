package dev.jagt.orchestrator.flow.session;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.session.Session;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("scenario:session-host/a-long-command")
class SessionSignCommandTest {

  private static final Session.Command SLEEP = new Session.Command("sleep", 90);

  @Test
  void countsNoQuietWhileAgentRunsCommandPastTheThreshold() {
    SessionSign.Read running =
        new SessionSign.Read(
            Session.Window.State.RUNNING,
            0,
            100,
            0,
            50,
            null,
            new SessionSign.Read.Running(SLEEP, 1_000));

    Session read = running.applyTo(Session.defaults().withMovedAt(100), 400);

    assertThat(read.quietSince()).isZero();
    assertThat(read.command()).isEqualTo(SLEEP);
  }

  @Test
  void countsTheQuietFromTheReadThatFindsTheCommandGone() {
    Session during = Session.defaults().withMovedAt(100).withCommand(SLEEP);
    SessionSign.Read gone =
        new SessionSign.Read(Session.Window.State.RUNNING, 0, 100, 0, 50, null, null);

    Session after = gone.applyTo(during, 300);
    Session later = gone.applyTo(after, 360);

    assertThat(after.command()).isNull();
    assertThat(after.quietSince()).isZero();
    assertThat(later.quietSince()).isEqualTo(300);
  }

  @Test
  void isQuietOnceTheCommandHasRunTheHangCeilingWithNoSign() {
    SessionSign.Read running =
        new SessionSign.Read(
            Session.Window.State.RUNNING,
            0,
            100,
            0,
            50,
            null,
            new SessionSign.Read.Running(SLEEP, 1_000));

    Session before = running.applyTo(Session.defaults().withMovedAt(100), 1_099);
    Session past = running.applyTo(Session.defaults().withMovedAt(100), 1_200);

    assertThat(before.quietSince()).isZero();
    assertThat(past.quietSince()).isEqualTo(1_100);
    assertThat(past.command()).isEqualTo(SLEEP);
  }

  @Test
  void isQuietAtTheVeryMomentTheHangCeilingIsReached() {
    SessionSign.Read running =
        new SessionSign.Read(
            Session.Window.State.RUNNING,
            0,
            100,
            0,
            50,
            null,
            new SessionSign.Read.Running(SLEEP, 1_000));

    Session read = running.applyTo(Session.defaults().withMovedAt(100), 1_100);

    assertThat(read.quietSince()).isEqualTo(1_100);
  }

  @Test
  void keepsTheHeldCommandWhereTheWindowWasNotRead() {
    SessionSign.Read unread =
        new SessionSign.Read(Session.Window.State.UNREAD, 0, 0, 0, 50, null, null);

    Session read = unread.applyTo(Session.defaults().withMovedAt(100).withCommand(SLEEP), 300);

    assertThat(read.command()).isEqualTo(SLEEP);
  }

  @Test
  void isNotQuietAfterAnySignFollowingTheHang() {
    SessionSign.Read running =
        new SessionSign.Read(
            Session.Window.State.RUNNING,
            0,
            100,
            0,
            50,
            null,
            new SessionSign.Read.Running(SLEEP, 1_000));
    Session reported = Session.defaults().withMovedAt(1_150).withCommand(SLEEP);

    Session read = running.applyTo(reported, 1_200);

    assertThat(read.quietSince()).isZero();
  }

  @Test
  void neverHangsWhereTheCeilingIsZero() {
    SessionSign.Read running =
        new SessionSign.Read(
            Session.Window.State.RUNNING,
            0,
            100,
            0,
            50,
            null,
            new SessionSign.Read.Running(SLEEP, 0));

    Session read = running.applyTo(Session.defaults().withMovedAt(100), 9_000_000);

    assertThat(read.quietSince()).isZero();
  }

  @Test
  void ignoresCommandLeftRunningAfterTheTurnEnded() {
    Session.Halt idle = new Session.Halt(Session.Halt.Kind.IDLE, 100, null);
    SessionSign.Read running =
        new SessionSign.Read(
            Session.Window.State.RUNNING,
            0,
            0,
            0,
            50,
            null,
            new SessionSign.Read.Running(SLEEP, 1_000));

    Session read = running.applyTo(Session.defaults().withMovedAt(50).withHalt(idle), 500);

    assertThat(read.command()).isNull();
    assertThat(read.quietSince()).isEqualTo(100);
  }
}
