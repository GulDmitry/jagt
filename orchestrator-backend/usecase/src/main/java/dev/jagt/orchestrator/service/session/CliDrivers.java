package dev.jagt.orchestrator.service.session;

import dev.jagt.orchestrator.port.agent.CliDriver;
import java.util.List;
import java.util.Optional;

/** Every CLI a rung may name, whichever one {@code orchestrator.agent.cli} runs. */
public record CliDrivers(List<CliDriver> all) {

  public CliDrivers {
    all = List.copyOf(all);
  }

  public List<String> clis() {
    return all.stream().map(driver -> driver.identity().cli()).toList();
  }

  public Optional<CliDriver> of(String cli) {
    return all.stream().filter(driver -> driver.identity().cli().equals(cli)).findFirst();
  }
}
