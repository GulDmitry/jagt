package dev.jagt.orchestrator.eval;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class EvalPorts {

  private static final Set<Integer> HANDED_OUT = ConcurrentHashMap.newKeySet();

  private EvalPorts() {}

  public static int free() {
    try {
      int port;
      do {
        port = probe();
      } while (!HANDED_OUT.add(port));
      return port;
    } catch (IOException noSocket) {
      throw new UncheckedIOException("no free loopback port besides " + HANDED_OUT, noSocket);
    }
  }

  private static int probe() throws IOException {
    try (ServerSocket socket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
      return socket.getLocalPort();
    }
  }
}
