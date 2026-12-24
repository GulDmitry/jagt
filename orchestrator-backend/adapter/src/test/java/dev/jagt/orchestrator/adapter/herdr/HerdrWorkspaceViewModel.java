package dev.jagt.orchestrator.adapter.herdr;

import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/** What the workspaces of a fake herdr server hold, read by label. */
@RequiredArgsConstructor
public final class HerdrWorkspaceViewModel {

  private final HerdrLayoutModel layout;

  public List<String> workspaceLabels() {
    return layout.getWorkspaces().stream().map(w -> w[1]).toList();
  }

  public List<String> tabLabelsIn(String workspace) {
    return layout.getWorkspaces().stream()
        .filter(w -> w[1].equals(workspace))
        .flatMap(w -> layout.getTabs().stream().filter(t -> t[1].equals(w[0])))
        .map(t -> t[2])
        .toList();
  }

  public String screenOf(String workspace, String label) {
    return paneOf(workspace, label).getScreen();
  }

  public Map<String, String> tokensOf(String workspace, String label) {
    return paneOf(workspace, label).getTokens();
  }

  private PaneModel paneOf(String workspace, String label) {
    String tab =
        layout.getWorkspaces().stream()
            .filter(w -> w[1].equals(workspace))
            .flatMap(w -> layout.getTabs().stream().filter(t -> t[1].equals(w[0])))
            .filter(t -> t[2].equals(label))
            .findFirst()
            .orElseThrow()[0];
    return layout.getPanes().values().stream()
        .filter(p -> p.getTabId().equals(tab))
        .findFirst()
        .orElseThrow();
  }
}
