package dev.jagt.orchestrator.startup.instance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;
import org.springframework.context.SmartLifecycle;

class RepositoryLockHoldTest {

  private final RepositoryLocks locks = mock(RepositoryLocks.class);
  private final RepositoryLockHold hold = new RepositoryLockHold(locks);

  @Test
  void takesTheLocksWhenTheContextIsRefreshed() {
    hold.take();

    verify(locks).take();
  }

  @Test
  void releasesTheLocksAtStopAndIsNoLongerRunning() {
    hold.start();

    hold.stop();

    verify(locks).release();
    assertThat(hold.isRunning()).isFalse();
  }

  @Test
  void isRunningOnceStarted() {
    hold.start();

    assertThat(hold.isRunning()).isTrue();
  }

  @Test
  void isNotRunningBeforeItStarts() {
    assertThat(hold.isRunning()).isFalse();
  }

  @Test
  void stopsAfterTheWebServerHasStopped() {
    assertThat(hold.getPhase())
        .isBetween(SmartLifecycle.DEFAULT_PHASE - 8192, SmartLifecycle.DEFAULT_PHASE - 1025);
  }
}
