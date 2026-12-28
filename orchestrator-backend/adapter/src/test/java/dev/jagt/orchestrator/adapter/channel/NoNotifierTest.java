package dev.jagt.orchestrator.adapter.channel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.host.HostMachine;
import java.util.Optional;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class NoNotifierTest {

  @Test
  void saysAtStartupWhichKeyEnablesBanners() {
    HostMachine host = mock(HostMachine.class);
    when(host.osName()).thenReturn("Mac OS X");

    assertThat(new NoNotifier(new DesktopSession(host)).notes())
        .singleElement()
        .satisfies(
            note -> assertThat(note.text()).contains("set `notifier` in jagt.yml to `desktop`"));
  }

  @Test
  @Tag("scenario:platform/banners-with-no-notifier")
  void saysNothingOnLinuxHostWithNoDisplay() {
    HostMachine host = mock(HostMachine.class);
    when(host.osName()).thenReturn("Linux");
    when(host.env("DISPLAY")).thenReturn(Optional.empty());
    when(host.env("WAYLAND_DISPLAY")).thenReturn(Optional.empty());

    assertThat(new NoNotifier(new DesktopSession(host)).notes()).isEmpty();
  }

  @Test
  void raisesNoProblemSoTheStartProceeds() {
    HostMachine host = mock(HostMachine.class);
    when(host.osName()).thenReturn("Linux");

    assertThat(new NoNotifier(new DesktopSession(host)).problems()).isEmpty();
  }
}
