package dev.jagt.orchestrator.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.adapter.channel.DesktopSession;
import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.declared.SeamChoices;
import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.port.host.Problem;
import java.util.List;
import org.junit.jupiter.api.Tag;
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

    List<Problem> problems =
        new PlatformCheck(
                properties,
                host,
                new SeamChoices(null, null, null, null, null, "kitty"),
                new DesktopSession(host))
            .problems();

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

    assertThat(
            new PlatformCheck(
                    properties,
                    host,
                    new SeamChoices(null, null, null, null, null, "kitty"),
                    new DesktopSession(host))
                .problems())
        .isEmpty();
  }

  @Test
  void saysThereIsNoPlatformToSetOnAnOperatingSystemJagtDoesNotDrive() {
    OrchestratorProperties properties = OrchestratorProperties.defaults().withPlatform("macos");

    HostMachine host = mock(HostMachine.class);
    when(host.osName()).thenReturn("Windows 11");

    assertThat(
            new PlatformCheck(
                    properties,
                    host,
                    new SeamChoices(null, null, null, null, null, "kitty"),
                    new DesktopSession(host))
                .problems())
        .extracting(Problem::key)
        .containsExactly("orchestrator.platform");
  }

  @Test
  void noteSaysFocusIsNotOfferedAndNamesTheKeyWhenNoTerminalIsChosen() {
    HostMachine host = mock(HostMachine.class);
    when(host.osName()).thenReturn("Mac OS X");

    List<Problem> notes =
        new PlatformCheck(
                OrchestratorProperties.defaults(),
                host,
                new SeamChoices(null, null, null, null, null, "none"),
                new DesktopSession(host))
            .notes();

    assertThat(notes).extracting(Problem::key).containsExactly("orchestrator.terminal");
    assertThat(notes.getFirst().text()).contains("focus is not offered", "`terminal`");
  }

  @Test
  @Tag("scenario:platform/banners-with-no-notifier")
  void noteIsSilentOnLinuxHostWithNoDisplayWhenNoTerminalIsChosen() {
    HostMachine host = mock(HostMachine.class);
    when(host.osName()).thenReturn("Linux");

    assertThat(
            new PlatformCheck(
                    OrchestratorProperties.defaults(),
                    host,
                    new SeamChoices(null, null, null, null, null, "none"),
                    new DesktopSession(host))
                .notes())
        .isEmpty();
  }

  @Test
  void noteIsSilentWhenTerminalIsChosen() {
    HostMachine host = mock(HostMachine.class);
    when(host.osName()).thenReturn("Linux");

    assertThat(
            new PlatformCheck(
                    OrchestratorProperties.defaults(),
                    host,
                    new SeamChoices(null, null, null, null, null, "ghostty"),
                    new DesktopSession(host))
                .notes())
        .isEmpty();
  }
}
