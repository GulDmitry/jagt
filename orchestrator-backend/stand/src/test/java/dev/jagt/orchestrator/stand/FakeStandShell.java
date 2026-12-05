package dev.jagt.orchestrator.stand;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

final class FakeStandShell implements StandShell.Runner {

  private final List<List<String>> seen = new ArrayList<>();
  private final String output;

  FakeStandShell(String output) {
    this.output = output;
  }

  @Override
  public StandShell.Result run(Path cwd, List<String> command, Map<String, String> env) {
    seen.add(command);
    return new StandShell.Result(0, output);
  }

  List<List<String>> seen() {
    return seen;
  }
}
