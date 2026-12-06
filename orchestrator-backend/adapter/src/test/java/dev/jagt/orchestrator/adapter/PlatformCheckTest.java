package dev.jagt.orchestrator.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.port.host.Problem;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PlatformCheckTest {

  @ParameterizedTest
  @CsvSource({"macos, Linux, linux", "linux, Mac OS X, macos"})
  void refusesToStartWhenTheConfiguredPlatformIsNotTheOneTheMachineReports(
      String configured, String osName, String expected) {
    OrchestratorProperties properties = OrchestratorProperties.defaults().withPlatform(configured);

    HostMachine host = mock(HostMachine.class);
    when(host.osName()).thenReturn(osName);

    List<Problem> problems = new PlatformCheck(properties, host).problems();

    assertThat(problems).extracting(Problem::key).containsExactly("orchestrator.platform");
    assertThat(problems.getFirst().text())
        .contains("'" + configured + "'", "'" + osName + "'", "Set it to '" + expected + "'");
  }

  @ParameterizedTest
  @CsvSource({"Linux", "Mac OS X"})
  void startsWhenThePlatformIsUnsetBecauseTheMachineIsAskedInsteadOfAssumingMacos(String osName) {
    OrchestratorProperties properties = OrchestratorProperties.defaults();

    HostMachine host = mock(HostMachine.class);
    when(host.osName()).thenReturn(osName);

    assertThat(new PlatformCheck(properties, host).problems()).isEmpty();
  }

  @Test
  void saysThereIsNoPlatformToSetOnAnOperatingSystemJagtDoesNotDrive() {
    OrchestratorProperties properties = OrchestratorProperties.defaults().withPlatform("macos");

    HostMachine host = mock(HostMachine.class);
    when(host.osName()).thenReturn("Windows 11");

    assertThat(new PlatformCheck(properties, host).problems())
        .extracting(Problem::key)
        .containsExactly("orchestrator.platform");
  }
}
