package dev.jagt.orchestrator.startup;

import dev.jagt.orchestrator.port.host.HostMachine;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

record WorkingDirHost(Path workingDir) implements HostMachine {

  @Override
  public String osName() {
    throw new UnsupportedOperationException();
  }

  @Override
  public Path home() {
    throw new UnsupportedOperationException();
  }

  @Override
  public Path temp() {
    throw new UnsupportedOperationException();
  }

  @Override
  public Optional<String> env(String name) {
    throw new UnsupportedOperationException();
  }

  @Override
  public boolean onPath(String name) {
    throw new UnsupportedOperationException();
  }

  @Override
  public String resolve(String name) {
    throw new UnsupportedOperationException();
  }

  @Override
  public Optional<Path> jar() {
    throw new UnsupportedOperationException();
  }

  @Override
  public List<Path> applicationDirs() {
    throw new UnsupportedOperationException();
  }
}
