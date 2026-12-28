package dev.jagt.orchestrator.adapter.codehost.cli;

import static dev.jagt.orchestrator.adapter.codehost.TestHostSettingsBuilder.hostSettings;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class HostCliDriverTest {

  @Test
  void namesTheKeyOfTheSelectionWhenItsCliIsNotInstalled() {
    HostCliDriver driver = mock(HostCliDriver.class, CALLS_REAL_METHODS);
    when(driver.hostCli())
        .thenReturn(
            new HostCli(
                mock(Processes.class),
                new ReachLedger(),
                "no-such-host-cli",
                _ -> List.of(),
                new TokenVariables(_ -> Optional.empty(), List.of())));

    assertThat(driver.problems(hostSettings().build()))
        .extracting(Problem::key)
        .containsExactly("orchestrator.codeHost");
  }
}
