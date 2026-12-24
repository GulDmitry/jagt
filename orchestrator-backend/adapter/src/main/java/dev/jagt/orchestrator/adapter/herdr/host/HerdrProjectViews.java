package dev.jagt.orchestrator.adapter.herdr.host;

import dev.jagt.orchestrator.adapter.herdr.HerdrApi;
import dev.jagt.orchestrator.adapter.herdr.HerdrReads;
import dev.jagt.orchestrator.adapter.terminal.ShellWords;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

/** A project's workspace: a tab per task, each mirroring the task's terminal live. */
@Service
@ConditionalOnProperty(name = "orchestrator.multiplexer", havingValue = "herdr")
@RequiredArgsConstructor
public class HerdrProjectViews {

  private static final String LABEL_PREFIX = "project ";

  private final HerdrApi api;
  private final HerdrSessions sessions;
  private final HerdrPanes panes;

  void show(String session, String taskId, String project) {
    Optional<HerdrReads.Window> source = sessions.find(session, taskId);
    if (source.isEmpty()) {
      return;
    }
    hide(session, taskId);
    String terminal =
        api.call(session, "pane.get", Map.of("pane_id", source.get().paneId()))
            .path("pane")
            .path("terminal_id")
            .asString("");
    HerdrReads.Window mirror = open(session, LABEL_PREFIX + project, taskId);
    panes.type(
        session, mirror, ShellWords.joined(api.command(session, "terminal", "attach", terminal)));
  }

  /** herdr closes a workspace with its last tab. */
  void hide(String session, String taskId) {
    for (JsonNode workspace : workspaces(session)) {
      Map<String, String> params = Map.of("workspace_id", workspaceId(workspace));
      for (JsonNode tab : api.call(session, "tab.list", params).path("tabs")) {
        if (taskId.equals(tab.path("label").asString(""))) {
          api.closeTab(session, tab.path("tab_id").asString(""));
        }
      }
    }
  }

  private HerdrReads.Window open(String session, String label, String taskId) {
    Optional<String> existing =
        workspaces(session).stream()
            .filter(workspace -> label.equals(workspace.path("label").asString("")))
            .map(HerdrProjectViews::workspaceId)
            .findFirst();
    String cwd = sessions.environment().root().toString();
    if (existing.isPresent()) {
      return window(
          api.call(
              session,
              "tab.create",
              Map.of("workspace_id", existing.get(), "label", taskId, "cwd", cwd, "focus", false)),
          taskId);
    }
    JsonNode created =
        api.call(session, "workspace.create", Map.of("label", label, "cwd", cwd, "focus", false));
    api.call(
        session,
        "tab.rename",
        Map.of("tab_id", created.path("tab").path("tab_id").asString(""), "label", taskId));
    return window(created, taskId);
  }

  private static HerdrReads.Window window(JsonNode created, String taskId) {
    return new HerdrReads.Window(
        created.path("tab").path("tab_id").asString(""),
        created.path("root_pane").path("pane_id").asString(""),
        taskId,
        false);
  }

  private List<JsonNode> workspaces(String session) {
    return api.tryCall(session, "workspace.list", Map.of())
        .map(list ->
            list.path("workspaces")
                .valueStream()
                .filter(workspace -> workspace.path("label").asString("").startsWith(LABEL_PREFIX))
                .toList())
        .orElse(List.of());
  }

  private static String workspaceId(JsonNode workspace) {
    return workspace.path("workspace_id").asString("");
  }
}
