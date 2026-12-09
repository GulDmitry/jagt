package dev.jagt.orchestrator.adapter.herdr;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import lombok.Getter;
import org.jspecify.annotations.Nullable;

/** The workspaces, tabs and panes a fake herdr server holds. */
@Getter
public final class FakeHerdrLayout {

  private final List<String[]> workspaces = new ArrayList<>();
  private final List<String[]> tabs = new ArrayList<>();
  private final Map<String, FakePane> panes = new HashMap<>();
  private final AtomicReference<String> focusedTab = new AtomicReference<>("");
  private final AtomicBoolean slowShell = new AtomicBoolean();
  private int counter;

  public FakeHerdrLayout withTab(String label, boolean agentRunning) {
    FakePane pane = createTab(workspaceId("jagt"), label);
    pane.launch(agentRunning);
    return this;
  }

  public FakeHerdrLayout withTypedLineNotYetRun(String label) {
    FakePane pane = createTab(workspaceId("jagt"), label);
    pane.show("$ exec sh -c 'agent'\n");
    return this;
  }

  public FakeHerdrLayout focusing(String label) {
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

  public FakeHerdrLayout showing(String label, String screen) {
    paneOf(label).show(screen);
    return this;
  }

  public String screenOf(String label) {
    return paneOf(label).getScreen();
  }

  public FakeHerdrLayout shellEchoes() {
    panes.values().stream().filter(p -> !p.getUnechoed().isEmpty()).forEach(FakePane::echoed);
    return this;
  }

  String workspaceId(String label) {
    return workspaces.stream()
        .filter(w -> w[1].equals(label))
        .findFirst()
        .orElseGet(() -> {
          String[] created = {"w" + (workspaces.size() + 1), label};
          workspaces.add(created);
          return created;
        })[0];
  }

  FakePane createTab(String workspace, String label) {
    counter++;
    String tabId = workspace + ":t" + counter;
    tabs.add(new String[] {tabId, workspace, label});
    FakePane pane = new FakePane(workspace + ":p" + counter, tabId);
    panes.put(pane.getId(), pane);
    return pane;
  }

  private FakePane paneOf(String label) {
    String tab = tabs.stream().filter(t -> t[2].equals(label)).findFirst().orElseThrow()[0];
    return panes.values().stream().filter(p -> p.getTabId().equals(tab)).findFirst().orElseThrow();
  }
}
