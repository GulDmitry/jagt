package dev.jagt.orchestrator.startup.instance;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.port.host.layout.Instance;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.env.MockEnvironment;

class HostRefusalsTest {

  @Test
  void asksNothingOfTheLiveInstance() {
    MockEnvironment live = new MockEnvironment().withProperty("orchestrator.live-port", "8290");

    assertThat(new HostRefusals(Instance.of("live"), live).problems()).isEmpty();
  }

  @Test
  void acceptsCopyOnItsOwnPortWithNoWindowAndNoBanner() {
    MockEnvironment copy =
        new MockEnvironment()
            .withProperty("orchestrator.live-port", "8290")
            .withProperty("server.port", "9301")
            .withProperty("orchestrator.terminal", "none")
            .withProperty("orchestrator.notifier", "none");

    assertThat(new HostRefusals(Instance.of("t1"), copy).problems()).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(strings = {"8290", "0", "-1"})
  void refusesCopyOnTheLivePortOrNoPortOfItsOwn(String port) {
    MockEnvironment copy =
        new MockEnvironment()
            .withProperty("orchestrator.live-port", "8290")
            .withProperty("server.port", port)
            .withProperty("orchestrator.terminal", "none")
            .withProperty("orchestrator.notifier", "none");

    assertThat(new HostRefusals(Instance.of("t1"), copy).problems())
        .extracting(Problem::key)
        .containsExactly("server.port");
  }

  @Test
  void refusesCopyThatOpensWindowOrShowsBanner() {
    MockEnvironment copy =
        new MockEnvironment()
            .withProperty("orchestrator.live-port", "8290")
            .withProperty("server.port", "9301")
            .withProperty("orchestrator.terminal", "window")
            .withProperty("orchestrator.notifier", "banner");

    assertThat(new HostRefusals(Instance.of("t1"), copy).problems())
        .extracting(Problem::key)
        .containsExactly("orchestrator.terminal", "orchestrator.notifier");
  }

  @Test
  void refusesCopyThatLeavesWindowAndBannerUnsetBecauseTheirDefaultsShowThem() {
    MockEnvironment copy =
        new MockEnvironment()
            .withProperty("orchestrator.live-port", "8290")
            .withProperty("server.port", "9301");

    assertThat(new HostRefusals(Instance.of("t1"), copy).problems())
        .extracting(Problem::key)
        .containsExactly("orchestrator.terminal", "orchestrator.notifier");
  }
}
