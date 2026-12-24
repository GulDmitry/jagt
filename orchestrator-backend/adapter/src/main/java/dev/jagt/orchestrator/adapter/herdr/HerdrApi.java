package dev.jagt.orchestrator.adapter.herdr;

import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.terminal.WindowsUnreadable;
import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.service.OneLine;
import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** herdr's JSON API as one call at a time, one socket per named session. */
@Service
@ConditionalOnProperty(name = "orchestrator.multiplexer", havingValue = "herdr")
@RequiredArgsConstructor
@Slf4j
public class HerdrApi {

  private static final String SERVER_DOWN = "server_not_running";
  private static final String PANE_GONE = "pane_not_found";
  private static final String TAB_GONE = "tab_not_found";

  private static final int START_TRIES = 100;
  private static final Duration START_POLL = Duration.ofMillis(100);

  private final HerdrHome home;
  private final Processes processes;
  private final HerdrWire wire;
  private final JsonMapper json = JsonMapper.builder().build();

  /**
   * The answer's {@code result}, empty where no server listens; a {@link Failed} where the server
   * refuses, an {@link IllegalStateException} where it cannot be read.
   */
  public Optional<JsonNode> tryCall(String session, String method, Map<String, ?> params) {
    try {
      Optional<String> reply = wire.exchange(home.socket(session), request(method, params));
      return reply.isEmpty() ? Optional.empty() : result(json.readTree(reply.get()));
    } catch (IOException | JacksonException unreadable) {
      throw new PortFailure("herdr " + method + " failed: " + unreadable.getMessage(), unreadable);
    }
  }

  /**
   * Hands each line the server sends after the request to the listener, until it answers false or
   * the server closes the connection; false where no server listens.
   */
  public boolean listen(
      String session, String method, Map<String, ?> params, Predicate<JsonNode> listener) {
    try {
      return wire.listen(
          home.socket(session),
          request(method, params),
          line -> listener.test(json.readTree(line)));
    } catch (IOException | JacksonException unreadable) {
      throw new PortFailure("herdr " + method + " failed: " + unreadable.getMessage(), unreadable);
    }
  }

  private String request(String method, Map<String, ?> params) {
    return json.writeValueAsString(Map.of("id", "jagt", "method", method, "params", params));
  }

  /** As {@link #tryCall}, for a server that must be there. */
  public JsonNode call(String session, String method, Map<String, ?> params) {
    return tryCall(session, method, params)
        .orElseThrow(() -> new PortFailure("herdr " + method + ": no server for " + session));
  }

  /**
   * What the action yields, empty where its pane is gone; a {@link WindowsUnreadable} where herdr
   * fails any other way.
   */
  public <T> Optional<T> ifPaneThere(Supplier<T> action) {
    try {
      return Optional.of(action.get());
    } catch (WindowsUnreadable unreadable) {
      throw unreadable;
    } catch (Failed failed) {
      if (PANE_GONE.equals(failed.code())) {
        return Optional.empty();
      }
      throw unreadable(failed);
    } catch (IllegalStateException failed) {
      throw unreadable(failed);
    }
  }

  /** The herdr CLI line for the session, its arguments after. */
  public List<String> command(String session, String... args) {
    return home.argv(session, args);
  }

  public void closeTab(String session, String tabId) {
    try {
      call(session, "tab.close", Map.of("tab_id", tabId));
    } catch (Failed failed) {
      if (!TAB_GONE.equals(failed.code())) {
        throw failed;
      }
    }
  }

  private static WindowsUnreadable unreadable(RuntimeException failed) {
    String cause = OneLine.clipped(Causes.of(failed));
    log.atWarn()
        .setMessage("herdr pane unreadable")
        .addKeyValue("cause", cause)
        .addKeyValue("effect", "the pane decides nothing this round")
        .setCause(failed)
        .log();
    return new WindowsUnreadable("herdr pane unreadable: " + cause);
  }

  /** Starts the session's server where none runs, outliving jagt, and waits until it answers. */
  public void ensureServer(String session) {
    if (tryCall(session, "ping", Map.of()).isPresent()) {
      return;
    }
    home.writeConfig();
    Process server = processes.runDetached(null, home.argv(session, "server"));
    try {
      for (int tries = 0; tries < START_TRIES; tries++) {
        if (server.waitFor(START_POLL.toMillis(), TimeUnit.MILLISECONDS)) {
          throw new PortFailure("herdr server for " + session + " exited at start");
        }
        if (tryCall(session, "ping", Map.of()).isPresent()) {
          return;
        }
      }
    } catch (InterruptedException interrupted) {
      Thread.currentThread().interrupt();
      throw new PortFailure("interrupted while starting herdr for " + session, interrupted);
    }
    throw new PortFailure("herdr server for " + session + " did not answer");
  }

  private Optional<JsonNode> result(JsonNode answer) {
    JsonNode error = answer.path("error");
    if (!error.isObject()) {
      return Optional.of(answer.path("result"));
    }
    String code = error.path("code").asString("");
    if (SERVER_DOWN.equals(code)) {
      return Optional.empty();
    }
    throw new Failed(code, error.path("message").asString(""));
  }

  /** The server answered with an error of its own. */
  public static final class Failed extends PortFailure {

    private static final long serialVersionUID = 1L;

    private final String code;

    Failed(String code, String message) {
      super(code + ": " + message);
      this.code = code;
    }

    public String code() {
      return code;
    }
  }
}
