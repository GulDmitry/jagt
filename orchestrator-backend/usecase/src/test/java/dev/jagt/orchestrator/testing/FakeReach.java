package dev.jagt.orchestrator.testing;

import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.port.reach.ReachLost;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.BooleanSupplier;

public final class FakeReach implements Reach {

  private final Map<String, Standing> standing = new TreeMap<>();

  @Override
  public void lost(ReachLost lost) {
    marked(lost, () -> true);
  }

  @Override
  public void lost(ReachLost lost, BooleanSupplier stands) {
    marked(lost, stands);
  }

  @Override
  public void marked(ReachLost lost) {
    marked(lost, () -> true);
  }

  @Override
  public void marked(ReachLost lost, BooleanSupplier stands) {
    standing.put(lost.key(), new Standing(lost, stands));
  }

  @Override
  public void reached(String project, String driver, String host) {
    standing.remove(new ReachLost(driver, host, List.of(), "").withProject(project).key());
  }

  @Override
  public List<ReachLost> standing() {
    standing.values().removeIf(one -> !one.stands().getAsBoolean());
    return standing.values().stream().map(Standing::lost).toList();
  }

  private record Standing(ReachLost lost, BooleanSupplier stands) {}
}
