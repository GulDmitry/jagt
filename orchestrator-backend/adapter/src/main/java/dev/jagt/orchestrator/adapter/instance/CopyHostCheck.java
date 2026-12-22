package dev.jagt.orchestrator.adapter.instance;

import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.port.host.StartupCheck;
import dev.jagt.orchestrator.port.host.layout.Instance;
import java.util.List;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * A copy keeps its sessions on a server of its own and under no unit of the live instance: the
 * session hosts and the supervisor it would share are refused by their keys.
 */
@Component
@RequiredArgsConstructor
public class CopyHostCheck implements StartupCheck {

  private final Instance instance;
  private final Environment environment;

  @Override
  public List<Problem> problems() {
    if (instance.isLive()) {
      return List.of();
    }
    return Stream.of(
            when(
                environment.getProperty("orchestrator.tmux.socket", "").isBlank(),
                "orchestrator.tmux.socket",
                "is empty, tmux's default server: a copy names its own"),
            when(
                "herdr".equals(environment.getProperty("orchestrator.multiplexer")),
                "orchestrator.multiplexer",
                "is 'herdr', which keeps its sessions in the human's home: a copy uses tmux"),
            when(
                "launchd".equals(environment.getProperty("orchestrator.supervisor")),
                "orchestrator.supervisor",
                "is 'launchd', whose unit belongs to the live instance: a copy is unsupervised"))
        .flatMap(List::stream)
        .toList();
  }

  @Override
  public boolean machine() {
    return false;
  }

  private List<Problem> when(boolean shared, String key, String what) {
    return shared
        ? List.of(
            new Problem(
                key, key + " " + what + " (orchestrator.instance is '" + instance.name() + "')."))
        : List.of();
  }
}
