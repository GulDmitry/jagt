package dev.jagt.orchestrator.startup;

import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.port.host.Processes;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * The host's own commit identity: a task's commit fails without one, and a session may not set it
 * itself. What it lacks is said at the start, never a reason to refuse it.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class GitIdentity {

  private static final Duration GIT = Duration.ofSeconds(10);
  private static final List<String> KEYS = List.of("user.name", "user.email");

  private final Processes processes;

  /** One note naming each key the host's global git config leaves unset, or the one unread. */
  public List<Problem> notes() {
    List<String> unset = new ArrayList<>();
    for (String key : KEYS) {
      try {
        if (!set(key)) {
          unset.add(key);
        }
      } catch (IllegalStateException unreadable) {
        log.atWarn()
            .setMessage("git identity unread")
            .addKeyValue("key", key)
            .addKeyValue("cause", unreadable.toString())
            .addKeyValue("effect", "the start goes on and says it could not read the key")
            .log();
        return List.of(
            new Problem("git " + key, "git " + key + " could not be read: " + unreadable));
      }
    }
    if (unset.isEmpty()) {
      return List.of();
    }
    String named = String.join(" and ", unset);
    String fix =
        String.join(
            "; ", unset.stream().map(key -> "git config --global " + key + " <value>").toList());
    return List.of(
        new Problem(
            "git " + named,
            "git " + named + " is not set for this host, so a task's commit fails. Run: " + fix));
  }

  private boolean set(String key) {
    Processes.Result read =
        processes.run(null, GIT, List.of("git", "config", "--global", "--get", key));
    return read.exitCode() == 0 && !read.stdout().isBlank();
  }
}
