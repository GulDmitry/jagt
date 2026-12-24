package dev.jagt.orchestrator.adapter.herdr;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiFunction;
import lombok.RequiredArgsConstructor;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/** The calls of a fake herdr server that read and send to panes. */
@RequiredArgsConstructor
final class HerdrPaneCallsModel {

  private static final Set<String> KEYS =
      Set.of(
          "esc", "up", "down", "left", "right", "tab", "space", "enter", "ctrl+c", "ctrl+u", "1",
          "2", "3", "4", "5", "6", "7", "8", "9");

  private final HerdrLayoutModel layout;

  Map<String, BiFunction<JsonNode, ObjectNode, Optional<String>>> calls() {
    return Map.of(
        "agent.prompt", this::prompt,
        "session.snapshot", this::snapshot,
        "pane.list", this::listPanes,
        "pane.rename", (params, _) -> missing(params),
        "pane.read", this::read,
        "pane.process_info", this::processInfo,
        "pane.send_text", (params, _) -> sent(params, params.path("text").asString(""), List.of()),
        "pane.send_keys", (params, _) -> sent(params, "", keys(params)),
        "pane.send_input",
            (params, _) -> sent(params, params.path("text").asString(""), keys(params)));
  }

  private static List<String> keys(JsonNode params) {
    return params.path("keys").valueStream().map(key -> key.asString("")).toList();
  }

  private Optional<String> listPanes(JsonNode params, ObjectNode result) {
    result.put("type", "pane_list");
    var list = result.putArray("panes");
    layout
        .getPanes()
        .values()
        .forEach(p -> list.addObject().put("pane_id", p.getId()).put("tab_id", p.getTabId()));
    return Optional.empty();
  }

  private Optional<String> snapshot(JsonNode params, ObjectNode result) {
    result.put("type", "session_snapshot");
    var list = result.putObject("snapshot").putArray("panes");
    layout.getPanes().values().forEach(p -> list.addObject().put("pane_id", p.getId()));
    return Optional.empty();
  }

  private Optional<String> prompt(JsonNode params, ObjectNode result) {
    PaneModel pane = layout.getPanes().get(params.path("target").asString(""));
    if (pane == null || !pane.isAgentRunning()) {
      return Optional.of("agent_not_found");
    }
    pane.append(params.path("text").asString("") + "<enter>");
    result.put("type", "agent_prompted");
    return Optional.empty();
  }

  private PaneModel target(JsonNode params) {
    return Objects.requireNonNull(layout.getPanes().get(params.path("pane_id").asString("")));
  }

  private Optional<String> missing(JsonNode params) {
    if (layout.getPanes().containsKey(params.path("pane_id").asString(""))) {
      return Optional.empty();
    }
    return Optional.of("pane_not_found");
  }

  private Optional<String> read(JsonNode params, ObjectNode result) {
    Optional<String> missing = missing(params);
    if (missing.isEmpty()) {
      result.put("type", "pane_read").putObject("read").put("text", target(params).getScreen());
    }
    return missing;
  }

  private Optional<String> processInfo(JsonNode params, ObjectNode result) {
    Optional<String> missing = missing(params);
    if (missing.isPresent()) {
      return missing;
    }
    PaneModel pane = target(params);
    ObjectNode info = result.put("type", "pane_process_info").putObject("process_info");
    info.put("shell_pid", 100);
    var processes = info.putArray("foreground_processes");
    if (pane.isLaunched()) {
      if (pane.isAgentRunning()) {
        processes.addObject().put("pid", 200).putArray("argv").add("agent");
        processes.addObject().put("pid", 100).putArray("argv").add("sh").add("-c").add("line");
      } else {
        processes.addObject().put("pid", 100).putArray("argv").add("sleep").add("15");
      }
    } else {
      processes.addObject().put("pid", 100).putArray("argv").add("-zsh");
    }
    return Optional.empty();
  }

  private Optional<String> sent(JsonNode params, String text, List<String> keys) {
    Optional<String> missing = missing(params);
    if (missing.isPresent()) {
      return missing;
    }
    if (!KEYS.containsAll(keys)) {
      return Optional.of("invalid_key");
    }
    PaneModel pane = target(params);
    if (layout.getSlowShell().get() && text.startsWith("exec sh -c ")) {
      pane.hold(text);
      return Optional.empty();
    }
    pane.append(text + String.join("", keys.stream().map(k -> "<" + k + ">").toList()));
    if (text.startsWith("exec sh -c ")) {
      pane.launch(true);
    }
    return Optional.empty();
  }
}
