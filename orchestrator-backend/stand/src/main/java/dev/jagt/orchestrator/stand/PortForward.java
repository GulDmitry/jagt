package dev.jagt.orchestrator.stand;

import java.io.IOException;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicReference;
import org.jspecify.annotations.Nullable;

final class PortForward {

  private final Path root;
  private final int port;
  private final KindEngine.Forwarder forwarder;
  private final AtomicReference<@Nullable Process> forward = new AtomicReference<>();

  PortForward(Path root, int port, KindEngine.Forwarder forwarder) {
    this.root = root;
    this.port = port;
    this.forwarder = forwarder;
  }

  void ensure() {
    Process current = forward.get();
    if (current != null && current.isAlive()) {
      return;
    }
    try {
      forward.set(forwarder.open(root, port));
    } catch (IOException e) {
      throw new StandFailure(
          "cannot forward port " + port + " of " + root.getFileName().toString(), e);
    }
  }

  void stop() {
    Process stopped = forward.getAndSet(null);
    if (stopped != null) {
      stopped.destroy();
    }
  }

  void close() {
    stop();
    forwarder.close();
  }
}
