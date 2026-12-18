package dev.jagt.orchestrator.testing;

import dev.jagt.orchestrator.port.agent.Rung;
import dev.jagt.orchestrator.service.RungProvisioning;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class FakeRungProvisioning implements RungProvisioning {

  private final List<Rung> provided = new ArrayList<>();
  private final List<List<Path>> provisionedIn = new ArrayList<>();

  @Override
  public void provide(Rung rung, List<Path> worktrees) {
    provided.add(rung);
    provisionedIn.add(worktrees);
  }

  public List<List<Path>> worktrees() {
    return List.copyOf(provisionedIn);
  }

  public List<Rung> provided() {
    return List.copyOf(provided);
  }
}
