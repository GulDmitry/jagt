package dev.jagt.orchestrator.adapter.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigFile.AgentConfig;
import dev.jagt.orchestrator.service.ConfigFile.SandboxConfig;
import dev.jagt.orchestrator.service.ConfigService;
import java.util.List;
import org.junit.jupiter.api.Test;

class ClaudeSandboxCheckTest {

  private final ConfigService config = mock(ConfigService.class);

  ClaudeSandboxCheckTest() {
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withAgent(
                    AgentConfig.defaults()
                        .withSandbox(SandboxConfig.defaults().withEnabled(true))));
  }

  @Test
  void refusesToStartOnLinuxWhenTheSandboxLacksItsRelay() {
    HostMachine host = mock(HostMachine.class);
    when(host.onPath("bwrap")).thenReturn(true);

    List<Problem> problems = new ClaudeSandboxCheck(config, host).problems();

    assertThat(problems)
        .extracting(Problem::key)
        .containsExactly("orchestrator.agent.sandbox.enabled");
  }

  @Test
  void reportsNothingOnLinuxOnceBothRelaysAreInstalled() {
    HostMachine host = mock(HostMachine.class);
    when(host.onPath("bwrap")).thenReturn(true);
    when(host.onPath("socat")).thenReturn(true);

    List<Problem> problems = new ClaudeSandboxCheck(config, host).problems();

    assertThat(problems).isEmpty();
  }
}
