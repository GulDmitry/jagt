package dev.jagt.orchestrator.testing;

import dev.jagt.orchestrator.port.host.CurrentPointer;
import java.io.IOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** The {@code current} of install roots that exist; pointing a root that does not fails. */
public final class FakeCurrentPointer implements CurrentPointer {

  private final Set<Path> installed = new HashSet<>();
  private final Map<Path, String> pointed = new HashMap<>();

  public FakeCurrentPointer installedAt(Path root) {
    installed.add(root);
    return this;
  }

  public Optional<String> pointedAt(Path root) {
    return Optional.ofNullable(pointed.get(root));
  }

  @Override
  public void point(Path root, String version) throws IOException {
    if (!installed.contains(root)) {
      throw new IOException("no install root at " + root);
    }
    pointed.put(root, version);
  }
}
