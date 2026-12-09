package dev.jagt.orchestrator.adapter.herdr;

import dev.jagt.orchestrator.adapter.herdr.HerdrReads.Window;
import dev.jagt.orchestrator.port.terminal.SessionHost.WindowsUnreadable;
import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.service.OneLine;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

/** One session's workspace and windows as herdr lists them now, nothing kept. */
@Service
@ConditionalOnProperty(name = "orchestrator.multiplexer", havingValue = "herdr")
@RequiredArgsConstructor
@Slf4j
public class HerdrListing {

  private final HerdrApi api;

  public Optional<String> workspaceId(String session) {
    return api.tryCall(session, "workspace.list", Map.of())
        .flatMap(list -> labelled(list, session));
  }

  /** A session or server that is not there lists no windows; any other failure is unknown. */
  public List<Window> windows(String session) {
    try {
      return workspaceId(session).map(id -> windowsOf(session, id)).orElse(List.of());
    } catch (IllegalStateException unreadable) {
      String cause = OneLine.clipped(Causes.of(unreadable));
      log.atWarn()
          .setMessage("herdr windows unreadable")
          .addKeyValue("session", session)
          .addKeyValue("cause", cause)
          .addKeyValue("effect", "no window opened, closed or reported this round")
          .setCause(unreadable)
          .log();
      throw new WindowsUnreadable(
          "herdr windows of " + session + " unreadable: " + cause, unreadable);
    }
  }

  private static Optional<String> labelled(JsonNode list, String session) {
    for (JsonNode workspace : list.path("workspaces")) {
      if (session.equals(workspace.path("label").asString(""))) {
        return Optional.of(workspace.path("workspace_id").asString(""));
      }
    }
    return Optional.empty();
  }

  private List<Window> windowsOf(String session, String workspaceId) {
    Map<String, String> params = Map.of("workspace_id", workspaceId);
    Map<String, String> firstPane = new HashMap<>();
    for (JsonNode pane : api.call(session, "pane.list", params).path("panes")) {
      firstPane.putIfAbsent(pane.path("tab_id").asString(""), pane.path("pane_id").asString(""));
    }
    List<Window> windows = new ArrayList<>();
    for (JsonNode tab : api.call(session, "tab.list", params).path("tabs")) {
      String tabId = tab.path("tab_id").asString("");
      if (firstPane.containsKey(tabId)) {
        String label = tab.path("label").asString("");
        String name = label.contains(" (") ? label.substring(0, label.indexOf(" (")) : label;
        windows.add(
            new Window(tabId, firstPane.get(tabId), name, tab.path("focused").asBoolean(false)));
      }
    }
    return windows;
  }
}
