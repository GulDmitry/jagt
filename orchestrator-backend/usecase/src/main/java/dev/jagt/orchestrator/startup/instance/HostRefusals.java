package dev.jagt.orchestrator.startup.instance;

import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.port.host.layout.Instance;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/** What a copy would take of the human's machine: the live board's port, a window, a banner. */
@Component
class HostRefusals {

  private final CopyProblems copy;
  private final Environment environment;

  HostRefusals(Instance instance, Environment environment) {
    this.copy = new CopyProblems(instance);
    this.environment = environment;
  }

  List<Problem> problems() {
    if (!copy.applies()) {
      return List.of();
    }
    return Stream.of(
            portProblem(),
            noneRequired("orchestrator.terminal", "opens a window on the human's screen"),
            noneRequired("orchestrator.notifier", "shows banners on the human's screen"))
        .flatMap(Optional::stream)
        .toList();
  }

  private Optional<Problem> portProblem() {
    int port = environment.getProperty("server.port", Integer.class, 0);
    int live = environment.getRequiredProperty("orchestrator.live-port", Integer.class);
    return port > 0 && port != live
        ? Optional.empty()
        : copy.of(
            "server.port",
            "is "
                + port
                + ", the live board's or none: a copy takes its own fixed port"
                + " (--server.port=<port>)");
  }

  private Optional<Problem> noneRequired(String key, String cause) {
    String value = environment.getProperty(key, "unset");
    return "none".equals(value)
        ? Optional.empty()
        : copy.of(key, "is '" + value + "' and " + cause + ": a copy sets it to 'none'");
  }
}
