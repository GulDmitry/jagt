package dev.jagt.orchestrator.adapter.release;

import dev.jagt.orchestrator.port.host.CurrentPointer;
import dev.jagt.orchestrator.testing.FakeCurrentPointer;
import java.nio.file.Path;

class InstalledCurrentPointerFakeContractTest extends InstalledCurrentPointerContractTest {

  private static final Path ROOT = Path.of("/install");

  private final FakeCurrentPointer pointer = new FakeCurrentPointer().installedAt(ROOT);

  @Override
  CurrentPointer pointer() {
    return pointer;
  }

  @Override
  Path installedRoot() {
    return ROOT;
  }

  @Override
  Path missingRoot() {
    return Path.of("/absent");
  }

  @Override
  String pointedAt(Path root) {
    return pointer.pointedAt(root).orElseThrow();
  }

  @Override
  boolean hasCurrent(Path root) {
    return pointer.pointedAt(root).isPresent();
  }
}
