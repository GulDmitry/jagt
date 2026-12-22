package dev.jagt.orchestrator.port.host.layout;

import java.util.Optional;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/** Which jagt this process is: {@code live}, the one the human runs, or a named isolated copy. */
public record Instance(String name) {

  public static final String LIVE = "live";

  private static final Pattern NAME = Pattern.compile("[a-z0-9][a-z0-9-]{0,30}");

  public Instance {
    Optional<String> refused = problem(name);
    if (refused.isPresent()) {
      throw new IllegalArgumentException(refused.get());
    }
  }

  /** Unset or blank is the live instance. */
  public static Instance of(@Nullable String named) {
    return new Instance(named == null || named.isBlank() ? LIVE : named.strip());
  }

  /** Why a name is no instance, asked before one is built; unset or blank is live and fine. */
  public static Optional<String> problem(@Nullable String named) {
    String name = named == null || named.isBlank() ? LIVE : named.strip();
    return NAME.matcher(name).matches()
        ? Optional.empty()
        : Optional.of(
            "orchestrator.instance '"
                + name
                + "' is not 1 to 31 of a-z, 0-9 and '-', starting with a letter or a digit");
  }

  public boolean isLive() {
    return LIVE.equals(name);
  }

  /** The server a copy's sessions live on, never the human's default one. */
  public String socket() {
    return "jagt-" + name;
  }
}
