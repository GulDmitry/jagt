package dev.jagt.orchestrator.adapter.herdr;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import lombok.Getter;
import org.jspecify.annotations.Nullable;

/** The workspaces, tabs and panes a fake herdr server holds. */
@Getter
public final class HerdrLayoutModel {

  private final List<String[]> workspaces = new ArrayList<>();
  private final List<String[]> tabs = new ArrayList<>();
  private final Map<String, PaneModel> panes = new HashMap<>();
  private final AtomicReference<String> focusedTab = new AtomicReference<>("");
  private final AtomicBoolean slowShell = new AtomicBoolean();
  private final AtomicLong agentPid = new AtomicLong(200);
  private final List<String> pushed = new ArrayList<>();
  private int counter;

  public HerdrLayoutModel withTab(String label, boolean agentRunning) {
    PaneModel pane = createTab(workspaceId("jagt"), label);
    pane.launch(agentRunning);
    return this;
  }

  public HerdrLayoutModel withTypedLineNotYetRun(String label) {
    PaneModel pane = createTab(workspaceId("jagt"), label);
    pane.show("$ exec sh -c 'agent'\n");
    return this;
  }

  public HerdrLayoutModel focusing(String label) {
    focusedTab.set(paneOf(label).getTabId());
    return this;
  }

  public @Nullable String focusedLabel() {
    return tabs.stream()
        .filter(t -> t[0].equals(focusedTab.get()))
        .findFirst()
        .map(t -> t[2])
        .orElse(null);
  }

  public HerdrLayoutModel showing(String label, String screen) {
    paneOf(label).show(screen);
    return this;
  }

  public String screenOf(String label) {
    return paneOf(label).getScreen();
  }

  public HerdrLayoutModel shellEchoes() {
    panes.values().stream().filter(p -> !p.getUnechoed().isEmpty()).forEach(PaneModel::echoed);
    return this;
  }

  String workspaceId(String label) {
    return workspaces.stream()
        .filter(w -> w[1].equals(label))
        .findFirst()
        .orElseGet(() -> {
          String[] created = {"w" + (workspaces.size() + 1), label};
          workspaces.add(created);
          createTab(created[0], "1");
          return created;
        })[0];
  }

  PaneModel createTab(String workspace, String label) {
    counter++;
    String tabId = workspace + ":t" + counter;
    tabs.add(new String[] {tabId, workspace, label});
    PaneModel pane = new PaneModel(workspace + ":p" + counter, tabId);
    panes.put(pane.getId(), pane);
    return pane;
  }

  private PaneModel paneOf(String label) {
    String tab = tabs.stream().filter(t -> t[2].equals(label)).findFirst().orElseThrow()[0];
    return panes.values().stream().filter(p -> p.getTabId().equals(tab)).findFirst().orElseThrow();
  }
}
