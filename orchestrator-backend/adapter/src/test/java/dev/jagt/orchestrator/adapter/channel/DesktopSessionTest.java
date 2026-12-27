package dev.jagt.orchestrator.adapter.channel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.host.HostMachine;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class DesktopSessionTest {

  @Test
  void existsOnMacosWithNoDisplayVariable() {
    HostMachine host = mock(HostMachine.class);
    when(host.osName()).thenReturn("Mac OS X");

    assertThat(new DesktopSession(host).exists()).isTrue();
  }

  @Test
  void existsOnLinuxWithX11Display() {
    HostMachine host = mock(HostMachine.class);
    when(host.osName()).thenReturn("Linux");
    when(host.env("DISPLAY")).thenReturn(Optional.of(":0"));

    assertThat(new DesktopSession(host).exists()).isTrue();
  }

  @Test
  void existsOnLinuxWithWaylandDisplay() {
    HostMachine host = mock(HostMachine.class);
    when(host.osName()).thenReturn("Linux");
    when(host.env("WAYLAND_DISPLAY")).thenReturn(Optional.of("wayland-0"));

    assertThat(new DesktopSession(host).exists()).isTrue();
  }

  @Test
  void isAbsentOnLinuxWithNeitherDisplay() {
    HostMachine host = mock(HostMachine.class);
    when(host.osName()).thenReturn("Linux");

    assertThat(new DesktopSession(host).exists()).isFalse();
  }

  @Test
  void isAbsentOnLinuxWhenTheDisplayVariablesAreBlank() {
    HostMachine host = mock(HostMachine.class);
    when(host.osName()).thenReturn("Linux");
    when(host.env("DISPLAY")).thenReturn(Optional.of(" "));
    when(host.env("WAYLAND_DISPLAY")).thenReturn(Optional.of(""));

    assertThat(new DesktopSession(host).exists()).isFalse();
  }
}
