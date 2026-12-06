package dev.jagt.orchestrator.stand;

import java.nio.file.Path;

record FakeStandWorld(StandStore store, StandProject project) implements StandWorld {

  @Override
  public Path scratch(String name) {
    return Path.of(name);
  }

  @Override
  public void note(String event) {}

  @Override
  public int relaysSeen() {
    return 0;
  }

  @Override
  public void say(String line) {}

  @Override
  public void restart(Restart how) {}
}
