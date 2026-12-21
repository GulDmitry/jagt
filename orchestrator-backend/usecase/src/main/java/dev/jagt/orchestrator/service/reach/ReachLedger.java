package dev.jagt.orchestrator.service.reach;

import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.port.reach.ReachLost;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** In memory: a restart reads again, and a read that still cannot reach says so at once. */
@Slf4j
@Component
public class ReachLedger implements Reach {

  private final Map<String, Standing> standing = new ConcurrentHashMap<>();

  @Override
  public void lost(ReachLost lost) {
    lost(lost, () -> true);
  }

  @Override
  public void lost(ReachLost lost, BooleanSupplier stands) {
    if (standing.put(lost.key(), new Standing(lost, stands)) == null) {
      log.atWarn()
          .setMessage("reach lost")
          .addKeyValue("driver", lost.driver())
          .addKeyValue("host", lost.host())
          .addKeyValue("cause", lost.said())
          .addKeyValue("fix", String.join(" ", lost.fix()))
          .addKeyValue("effect", "the board's head says so, no task stops")
          .log();
    }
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
    // The log line alone depends on the removal's result: no outcome tests it.
    if (standing.remove(new ReachLost(driver, host, List.of(), "").withProject(project).key())
        != null) {
      log.atInfo()
          .setMessage("reach restored")
          .addKeyValue("project", project)
          .addKeyValue("driver", driver)
          .addKeyValue("host", host)
          .log();
    }
  }

  @Override
  public List<ReachLost> standing() {
    standing.values().stream()
        .filter(one -> !one.stands().getAsBoolean())
        .forEach(
            one -> reached(one.lost().scope().project(), one.lost().driver(), one.lost().host()));
    return standing.values().stream()
        .map(Standing::lost)
        .sorted(Comparator.comparing(ReachLost::key))
        .toList();
  }

  private record Standing(ReachLost lost, BooleanSupplier stands) {}
}
