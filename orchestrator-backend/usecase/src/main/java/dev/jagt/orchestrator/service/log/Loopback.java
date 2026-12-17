package dev.jagt.orchestrator.service.log;

import dev.jagt.orchestrator.service.Causes;
import java.net.InetAddress;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public final class Loopback {

  private static final String LOCALHOST = "localhost";

  private Loopback() {}

  public static boolean of(String host) {
    if (LOCALHOST.equalsIgnoreCase(host)) {
      return true;
    }
    String literal =
        host.startsWith("[") && host.endsWith("]") ? host.substring(1, host.length() - 1) : host;
    try {
      return InetAddress.ofLiteral(literal).isLoopbackAddress();
    } catch (IllegalArgumentException notLiteral) {
      log.atDebug()
          .setMessage("not an address literal")
          .addKeyValue("cause", Causes.of(notLiteral))
          .setCause(notLiteral)
          .log();
      return false;
    }
  }
}
