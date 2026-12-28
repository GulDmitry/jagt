package dev.jagt.orchestrator.adapter.herdr;

import java.util.Map;
import java.util.Optional;
import java.util.function.BiFunction;
import lombok.RequiredArgsConstructor;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/** The calls of a fake herdr server that read and change workspaces and tabs. */
@RequiredArgsConstructor
final class HerdrTabCallsModel {

  private final HerdrLayoutModel layout;

  Map<String, BiFunction<JsonNode, ObjectNode, Optional<String>>> calls() {
    return Map.of(
        "ping", this::ping,
        "workspace.list", this::listWorkspaces,
        "workspace.create", this::createWorkspace,
        "tab.list", this::listTabs,
        "tab.create", this::tabCreated,
        "tab.close", this::closeTab,
        "tab.focus", this::focusTab,
        "tab.rename", this::renameTab);
  }

  private Optional<String> ping(JsonNode params, ObjectNode result) {
    result.put("type", "pong");
    return Optional.empty();
  }

  private Optional<String> listWorkspaces(JsonNode params, ObjectNode result) {
    result.put("type", "workspace_list");
    var list = result.putArray("workspaces");
    layout
        .getWorkspaces()
        .forEach(w -> list.addObject().put("workspace_id", w[0]).put("label", w[1]));
    return Optional.empty();
  }

  private Optional<String> createWorkspace(JsonNode params, ObjectNode result) {
    String id = layout.workspaceId(params.path("label").asString(""));
    String rootTab =
        layout.getTabs().stream().filter(t -> t[1].equals(id)).findFirst().orElseThrow()[0];
    PaneModel root =
        layout.getPanes().values().stream()
            .filter(p -> p.getTabId().equals(rootTab))
            .findFirst()
            .orElseThrow();
    result.put("type", "workspace_created").putObject("workspace").put("workspace_id", id);
    result.putObject("tab").put("tab_id", root.getTabId());
    result.putObject("root_pane").put("pane_id", root.getId()).put("tab_id", root.getTabId());
    return Optional.empty();
  }

  private Optional<String> listTabs(JsonNode params, ObjectNode result) {
    result.put("type", "tab_list");
    var list = result.putArray("tabs");
    layout.getTabs().stream()
        .filter(t -> t[1].equals(params.path("workspace_id").asString("")))
        .forEach(t ->
            list.addObject()
                .put("tab_id", t[0])
                .put("workspace_id", t[1])
                .put("label", t[2])
                .put("focused", t[0].equals(layout.getFocusedTab().get())));
    return Optional.empty();
  }

  private Optional<String> focusTab(JsonNode params, ObjectNode result) {
    String tabId = params.path("tab_id").asString("");
    if (layout.getTabs().stream().noneMatch(t -> t[0].equals(tabId))) {
      return Optional.of("tab_not_found");
    }
    layout.getFocusedTab().set(tabId);
    return Optional.empty();
  }

  private Optional<String> tabCreated(JsonNode params, ObjectNode result) {
    PaneModel pane =
        layout.createTab(
            params.path("workspace_id").asString(""), params.path("label").asString(""));
    if (params.path("focus").asBoolean(true)) {
      layout.getFocusedTab().set(pane.getTabId());
    }
    result.put("type", "tab_created");
    result.putObject("tab").put("tab_id", pane.getTabId());
    result.putObject("root_pane").put("pane_id", pane.getId()).put("tab_id", pane.getTabId());
    return Optional.empty();
  }

  private Optional<String> closeTab(JsonNode params, ObjectNode result) {
    String tabId = params.path("tab_id").asString("");
    int at = layout.getTabs().stream().map(t -> t[0]).toList().indexOf(tabId);
    if (at < 0) {
      return Optional.of("tab_not_found");
    }
    String workspace = layout.getTabs().remove(at)[1];
    layout.getPanes().values().removeIf(p -> p.getTabId().equals(tabId));
    if (layout.getTabs().stream().noneMatch(t -> t[1].equals(workspace))) {
      layout.getWorkspaces().removeIf(w -> w[0].equals(workspace));
    }
    if (tabId.equals(layout.getFocusedTab().get())) {
      layout
          .getFocusedTab()
          .set(layout.getTabs().isEmpty() ? "" : layout.getTabs().get(Math.max(0, at - 1))[0]);
    }
    return Optional.empty();
  }

  private Optional<String> renameTab(JsonNode params, ObjectNode result) {
    String tabId = params.path("tab_id").asString("");
    String label = params.path("label").asString("");
    for (String[] tab : layout.getTabs()) {
      if (tab[0].equals(tabId)) {
        tab[2] = label;
        return Optional.empty();
      }
    }
    return Optional.of("tab_not_found");
  }
}
