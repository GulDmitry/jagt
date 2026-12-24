package dev.jagt.orchestrator.adapter.herdr;

import java.util.Map;
import java.util.Optional;
import java.util.function.BiFunction;
import lombok.RequiredArgsConstructor;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/** The calls of a fake herdr server that list and describe panes. */
@RequiredArgsConstructor
final class HerdrPaneListingModel {

  private final HerdrLayoutModel layout;

  Map<String, BiFunction<JsonNode, ObjectNode, Optional<String>>> calls() {
    return Map.of(
        "session.snapshot",
        this::snapshot,
        "pane.list",
        this::listPanes,
        "pane.get",
        this::getPane);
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

  private Optional<String> getPane(JsonNode params, ObjectNode result) {
    PaneModel pane = layout.getPanes().get(params.path("pane_id").asString(""));
    if (pane == null) {
      return Optional.of("pane_not_found");
    }
    result.put("type", "pane_info");
    result
        .putObject("pane")
        .put("pane_id", pane.getId())
        .put("tab_id", pane.getTabId())
        .put("terminal_id", "term_" + pane.getId());
    return Optional.empty();
  }
}
