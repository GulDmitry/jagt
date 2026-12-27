package dev.jagt.orchestrator.adapter.channel;

import dev.jagt.orchestrator.port.host.HostMachine;
import java.util.Locale;
import org.springframework.stereotype.Component;

/** Whether a person sits at this machine: Linux has one only with an X11 or Wayland display. */
@Component
public class DesktopSession {

  private final HostMachine host;

  public DesktopSession(HostMachine host) {
    this.host = host;
  }

  public boolean exists() {
    if (!host.osName().toLowerCase(Locale.ROOT).contains("linux")) {
      return true;
    }
    return host.env("DISPLAY").filter(value -> !value.isBlank()).isPresent()
        || host.env("WAYLAND_DISPLAY").filter(value -> !value.isBlank()).isPresent();
  }
}
