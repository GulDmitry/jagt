package dev.jagt.orchestrator.stand;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

final class ProcessInspection implements JagtInspection {

  private final Path root;
  private final ProcessStartup startup;

  ProcessInspection(Path root, ProcessStartup startup) {
    this.root = root;
    this.startup = startup;
  }

  @Override
  public long pid() {
    return startup.running().pid();
  }

  @Override
  public String windows() {
    return StandShell.windows(root);
  }

  @Override
  public String screens() {
    return StandShell.screens(root);
  }

  @Override
  public Path data() {
    return root;
  }

  @Override
  public StandShell.Result exec(String... command) {
    return StandShell.run(root, List.of(command));
  }

  @Override
  public String log() {
    try {
      return Files.readString(root.resolve("jagt.out"));
    } catch (IOException e) {
      throw new StandFailure("cannot read jagt's output under " + root, e);
    }
  }
}
