package dev.jagt.orchestrator.surface.ui.log;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import org.springframework.core.env.ConfigurableEnvironment;

final class BoardPort {

  private BoardPort() {}

  static String configured(ConfigurableEnvironment environment) {
    return environment.getProperty("server.port", "").trim();
  }

  static boolean taken(String port) {
    try {
      int number = Integer.parseInt(port);
      try (ServerSocket probe = new ServerSocket()) {
        probe.bind(new InetSocketAddress(InetAddress.getLoopbackAddress(), number));
        return false;
      }
    } catch (IOException _) {
      return true;
    } catch (IllegalArgumentException _) {
      return false;
    }
  }
}
