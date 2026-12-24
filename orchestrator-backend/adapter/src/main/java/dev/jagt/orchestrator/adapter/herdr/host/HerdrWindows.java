package dev.jagt.orchestrator.adapter.herdr.host;

import dev.jagt.orchestrator.adapter.herdr.HerdrApi;
import dev.jagt.orchestrator.adapter.herdr.HerdrListing;
import dev.jagt.orchestrator.adapter.herdr.HerdrReads;
import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.service.OneLine;
import java.nio.file.Path;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

/** A session's workspace and the tabs in it: made, closed, focused and labelled. */
@Service
@ConditionalOnProperty(name = "orchestrator.multiplexer", havingValue = "herdr")
@RequiredArgsConstructor
@Slf4j
public class HerdrWindows {

  private static final String STATUS_TOKEN = "jagt_status";
  private static final String MOVE_TOKEN = "jagt_move";

  private final HerdrApi api;
  private final HerdrListing listing;
  private final HerdrReads reads;
  private final HerdrPanes panes;
  private final HerdrViewer viewer;

  String ensureWorkspace(String session, Path root) {
    api.ensureServer(session);
    return listing.workspaceId(session).orElseGet(() -> createWorkspace(session, root));
  }

  private String createWorkspace(String session, Path root) {
    String id =
        api.call(
                session,
                "workspace.create",
                Map.of("label", session, "cwd", root.toString(), "focus", false))
            .path("workspace")
            .path("workspace_id")
            .asString("");
    reads.changed();
    return id;
  }

  HerdrReads.Window open(String session, String workspace, String name, Path cwd, String command) {
    JsonNode created =
        api.call(
            session,
            "tab.create",
            Map.of(
                "workspace_id", workspace, "label", name, "cwd", cwd.toString(), "focus", false));
    reads.changed();
    HerdrReads.Window window =
        new HerdrReads.Window(
            created.path("tab").path("tab_id").asString(""),
            created.path("root_pane").path("pane_id").asString(""),
            name,
            false);
    try {
      panes.type(session, window, command);
    } catch (IllegalStateException failed) {
      close(session, window.tabId());
      throw failed;
    }
    reads.started(window);
    return window;
  }

  boolean close(String session, String tabId) {
    try {
      api.closeTab(session, tabId);
      return true;
    } catch (IllegalStateException failed) {
      log.atWarn()
          .setMessage("herdr tab close failed")
          .addKeyValue("window", tabId)
          .addKeyValue("cause", OneLine.clipped(Causes.of(failed)))
          .setCause(failed)
          .log();
      return false;
    }
  }

  void focus(String session, HerdrReads.Window window) {
    api.call(session, "tab.focus", Map.of("tab_id", window.tabId()));
  }

  void label(String session, HerdrReads.Window window, String alias) {
    String fullLabel = window.name() + " (" + alias + ")";
    api.call(session, "pane.rename", Map.of("pane_id", window.paneId(), "label", alias));
    api.call(session, "tab.rename", Map.of("tab_id", window.tabId(), "label", fullLabel));
  }

  void report(String session, HerdrReads.Window window, String status, String move) {
    api.call(
        session,
        "pane.report_metadata",
        Map.of(
            "pane_id",
            window.paneId(),
            "source",
            "jagt",
            "tokens",
            Map.of(STATUS_TOKEN, status, MOVE_TOKEN, move)));
  }

  void ensureViewer(String session, String dedicatedTitle, Path viewerDir) {
    viewer.ensure(session, dedicatedTitle, viewerDir);
  }
}
