package dev.jagt.orchestrator.adapter.herdr;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Optional;
import java.util.function.Predicate;

/** One request line to a herdr session's socket, and the answer line or lines back. */
public interface HerdrWire {

  /** The answer line; empty where no server listens on the socket. */
  Optional<String> exchange(Path socket, String request) throws IOException;

  /**
   * Keeps the connection open after the request and hands each line the server sends to the
   * listener, until it answers false or the server closes the connection; false where no server
   * listens on the socket.
   */
  boolean listen(Path socket, String request, Predicate<String> listener) throws IOException;
}
