package dev.jagt.orchestrator.adapter.release;

import dev.jagt.orchestrator.port.host.CurrentPointer;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;

class InstalledCurrentPointerLiveContractTest extends InstalledCurrentPointerContractTest {

  private final CurrentPointer pointer = new InstalledCurrentPointer();

  private Path root;

  @BeforeEach
  void installsAt(@TempDir Path folder) {
    root = folder;
  }

  @Override
  CurrentPointer pointer() {
    return pointer;
  }

  @Override
  Path installedRoot() {
    return root;
  }

  @Override
  Path missingRoot() {
    return root.resolve("absent");
  }

  @Override
  String pointedAt(Path installed) throws IOException {
    return Files.readSymbolicLink(installed.resolve("current")).getFileName().toString();
  }

  @Override
  boolean hasCurrent(Path installed) {
    return Files.exists(installed.resolve("current"), LinkOption.NOFOLLOW_LINKS);
  }
}
