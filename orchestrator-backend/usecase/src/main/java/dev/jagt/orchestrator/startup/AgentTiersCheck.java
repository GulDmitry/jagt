package dev.jagt.orchestrator.startup;

import dev.jagt.orchestrator.port.agent.AgentRuntime;
import dev.jagt.orchestrator.port.agent.CliDriver;
import dev.jagt.orchestrator.port.agent.Rung;
import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.port.host.StartupCheck;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.session.CliDrivers;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * A rung its driver does not accept would start no session on it, so it is refused rather than
 * ignored; a rung may name any CLI jagt has a driver for.
 */
@Component
@RequiredArgsConstructor
public class AgentTiersCheck implements StartupCheck {

  private static final String KEY = "orchestrator.agent.tiers";

  private static final String ROUTES = "orchestrator.agent.routes";

  private final ConfigService configService;
  private final AgentRuntime agentRuntime;
  private final CliDrivers drivers;

  @Override
  public List<Problem> problems() {
    List<Problem> problems = new ArrayList<>();
    ConfigFile.AgentConfig agent = configService.load().agent();
    List<Rung> rungs = agent.tiersFor(agentRuntime);
    List<String> clis = clis();
    for (int n = 0; n < rungs.size(); n++) {
      Rung rung = rungs.get(n);
      refuse(problems, n, "cli", rung.cli(), clis);
      Optional<AgentRuntime> driver = driverOf(rung.cli());
      if (driver.isPresent()) {
        boolean running = rung.cli().isEmpty() || rung.cli().equals(agentRuntime.cli());
        List<String> models = running ? agent.modelsFor(agentRuntime) : driver.get().models();
        refuse(problems, n, "model", rung.model(), models);
        refuse(problems, n, "effort", rung.effort(), driver.get().efforts());
      }
    }
    agent
        .routes()
        .forEach((type, number) -> {
          if (number < 1 || number > rungs.size()) {
            String at = ROUTES + "." + type;
            problems.add(
                new Problem(
                    at, at + ": " + number + " is not one of the " + rungs.size() + " rungs"));
          }
        });
    return problems;
  }

  private List<String> clis() {
    List<String> clis = new ArrayList<>(drivers.clis());
    if (!agentRuntime.cli().isBlank() && !clis.contains(agentRuntime.cli())) {
      clis.add(agentRuntime.cli());
    }
    return clis;
  }

  /** Blank is the running CLI; a CLI no driver names is refused on its own key alone. */
  private Optional<AgentRuntime> driverOf(String cli) {
    return cli.isEmpty() || cli.equals(agentRuntime.cli())
        ? Optional.of(agentRuntime)
        : drivers.of(cli).map(CliDriver::identity);
  }

  private static void refuse(
      List<Problem> problems, int n, String key, String value, List<String> accepted) {
    if (value.isEmpty() || accepted.isEmpty() || accepted.contains(value)) {
      return;
    }
    String at = KEY + "[" + n + "]." + key;
    problems.add(new Problem(at, at + ": '" + value + "' is not one of " + accepted));
  }
}
