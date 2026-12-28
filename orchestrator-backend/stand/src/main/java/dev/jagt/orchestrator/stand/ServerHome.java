package dev.jagt.orchestrator.stand;

import java.io.IOException;
import java.nio.file.Path;

/** What jagt starts on under a run's root: its {@code jagt.yml}, its projects and its agent. */
@FunctionalInterface
public interface ServerHome {

  void write(Path shipped, Place place, String password) throws IOException;

  /** {@code inside} is the root as jagt sees it, {@code port} the one jagt listens on there. */
  record Place(Path root, Path inside, int port, boolean image) {}
}
