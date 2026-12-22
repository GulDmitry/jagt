package dev.jagt.orchestrator.adapter.instance;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.port.host.layout.Instance;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class CopyHostCheckTest {

  @Test
  void asksNothingOfTheLiveInstance() {
    MockEnvironment live =
        new MockEnvironment()
            .withProperty("orchestrator.multiplexer", "herdr")
            .withProperty("orchestrator.supervisor", "launchd");

    assertThat(new CopyHostCheck(Instance.of("live"), live).problems()).isEmpty();
  }

  @Test
  void acceptsCopyOnItsOwnSessionServerWithNoSupervisor() {
    MockEnvironment copy =
        new MockEnvironment()
            .withProperty("orchestrator.tmux.socket", "jagt-t1")
            .withProperty("orchestrator.multiplexer", "tmux")
            .withProperty("orchestrator.supervisor", "none");

    assertThat(new CopyHostCheck(Instance.of("t1"), copy).problems()).isEmpty();
  }

  @Test
  void refusesCopyOnTheDefaultSessionServer() {
    MockEnvironment copy = new MockEnvironment().withProperty("orchestrator.tmux.socket", " ");

    assertThat(new CopyHostCheck(Instance.of("t1"), copy).problems())
        .extracting(Problem::key)
        .containsExactly("orchestrator.tmux.socket");
  }

  @Test
  void refusesCopyThatUsesAnotherSessionHostOrIsSupervised() {
    MockEnvironment copy =
        new MockEnvironment()
            .withProperty("orchestrator.tmux.socket", "jagt-t1")
            .withProperty("orchestrator.multiplexer", "herdr")
            .withProperty("orchestrator.supervisor", "launchd");

    assertThat(new CopyHostCheck(Instance.of("t1"), copy).problems())
        .extracting(Problem::key)
        .containsExactly("orchestrator.multiplexer", "orchestrator.supervisor");
  }

  @Test
  void runsWhateverTheMachineIsBecauseItReadsJagtsOwnConfiguration() {
    assertThat(new CopyHostCheck(Instance.of("t1"), new MockEnvironment()).machine()).isFalse();
  }
}
