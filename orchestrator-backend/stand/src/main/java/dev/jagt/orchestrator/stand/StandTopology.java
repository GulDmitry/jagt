package dev.jagt.orchestrator.stand;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.nio.file.Path;

public final class StandTopology {

  private static final Path POD_FIXTURES = Path.of("/data/stand");
  private static final int IMAGE_PORT = 8290;

  private final String engine;

  StandTopology(String engine) {
    this.engine = engine;
  }

  static int freePort() {
    InetAddress loopback = InetAddress.getLoopbackAddress();
    try (ServerSocket socket = new ServerSocket(0, 1, loopback)) {
      return socket.getLocalPort();
    } catch (IOException e) {
      throw new StandFailure("no free port on " + loopback.getHostAddress(), e);
    }
  }

  /**
   * Whether jagt's image is what runs, so the run reads nothing of the host but what is mounted.
   */
  public boolean image() {
    return !StandEngine.HOST.equals(engine);
  }

  /** Whether jagt sees the run's root at the path the host sees it. */
  public boolean sharesRoot() {
    return !StandEngine.KIND.equals(engine);
  }

  public Path inside(Path root) {
    return sharesRoot() ? root : POD_FIXTURES;
  }

  public int insidePort(int port) {
    return image() ? IMAGE_PORT : port;
  }

  /** The host port jagt is reached on; 0 where the container engine lets Docker choose it. */
  public int hostPort() {
    return StandEngine.COMPOSE.equals(engine) ? 0 : freePort();
  }

  public int publicPort(int port) {
    return port > 0 ? port : IMAGE_PORT;
  }

  public StandMarker mark(StandMarker marker, Path root) {
    String name = root.getFileName().toString();
    return switch (engine) {
      case StandEngine.COMPOSE -> marker.withContainer(name);
      case StandEngine.KIND -> marker.withCluster(name);
      default -> marker;
    };
  }
}
