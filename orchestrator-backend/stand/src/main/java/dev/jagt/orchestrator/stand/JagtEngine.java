package dev.jagt.orchestrator.stand;

import java.util.Map;
import org.jspecify.annotations.Nullable;

public interface JagtEngine extends AutoCloseable {

  int port();

  StandBoard board();

  JagtInspection inspection();

  /** The status of a request from a peer that is not loopback to jagt, however jagt is reached. */
  default int fromOutside(String path, Map<String, String> headers, @Nullable String body) {
    return board().probe().anonymously(path, headers, body);
  }

  JagtEngine restart(Restart how);

  /** Sends jagt SIGTERM and returns once it has exited and nothing revives it. */
  void terminate();

  @Override
  void close();
}
