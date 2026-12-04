package dev.jagt.orchestrator.adapter.herdr;

import dev.jagt.orchestrator.adapter.host.Executables;
import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.host.StartupCheck;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

@Slf4j
@Component
@ConditionalOnProperty(name = "orchestrator.multiplexer", havingValue = "herdr")
@RequiredArgsConstructor
public class HerdrCheck implements StartupCheck {

  static final int PROTOCOL = 22;

  private static final String KEY = "orchestrator.herdr.command";
  private static final Duration ANSWER_WITHIN = Duration.ofSeconds(20);

  private final HerdrProperties properties;
  private final Processes processes;
  private final JsonMapper json = JsonMapper.builder().build();

  @Override
  public List<Problem> problems() {
    String resolved = Executables.resolve(properties.command());
    if (Executables.unresolved(resolved)) {
      return List.of(
          new Problem(
              KEY,
              "orchestrator.multiplexer is herdr, but orchestrator.herdr.command: '"
                  + properties.command()
                  + "' is not on PATH nor in the usual install directories. Install herdr, set the"
                  + " key to a full path, or set orchestrator.multiplexer to tmux."));
    }
    String found = foundProtocol(resolved);
    if (found.equals(String.valueOf(PROTOCOL))) {
      return List.of();
    }
    return List.of(
        new Problem(
            KEY,
            "herdr speaks protocol "
                + found
                + ", jagt was built against protocol "
                + PROTOCOL
                + ". Install the herdr release speaking protocol "
                + PROTOCOL
                + ", or set orchestrator.multiplexer to tmux."));
  }

  private String foundProtocol(String binary) {
    try {
      Processes.Result result =
          processes.run(null, ANSWER_WITHIN, List.of(binary, "api", "schema", "--json"));
      if (result.exitCode() != 0) {
        return "unknown (api schema exit " + result.exitCode() + ")";
      }
      var protocol = json.readTree(result.stdout()).path("protocol");
      return protocol.isIntegralNumber() ? protocol.asString() : "unknown (no protocol in answer)";
    } catch (IllegalStateException | JacksonException e) {
      log.atWarn()
          .setMessage("herdr protocol unreadable")
          .addKeyValue("command", binary)
          .addKeyValue("cause", e)
          .log();
      return "unknown (" + e.getClass().getSimpleName() + ")";
    }
  }
}
