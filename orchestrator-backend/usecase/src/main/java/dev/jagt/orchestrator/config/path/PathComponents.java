package dev.jagt.orchestrator.config.path;

import dev.jagt.orchestrator.port.host.Layout;
import dev.jagt.orchestrator.port.host.layout.CodeReviewPaths;
import dev.jagt.orchestrator.port.host.layout.MarkerPaths;
import dev.jagt.orchestrator.port.host.layout.OlderPlacements;
import dev.jagt.orchestrator.port.host.layout.RecordPaths;
import dev.jagt.orchestrator.port.host.layout.ScratchPaths;
import dev.jagt.orchestrator.port.host.layout.TaskPaths;

/** Every path component, cut from one layout. */
public record PathComponents(
    Layout layout,
    TaskPaths taskPaths,
    ScratchPaths scratchPaths,
    RecordPaths recordPaths,
    CodeReviewPaths codeReviewPaths,
    MarkerPaths markerPaths,
    OlderPlacements olderPlacements)
    implements TaskFolders {

  @Override
  public PathComponents components() {
    return this;
  }

  static PathComponents over(Layout layout) {
    TaskPaths taskPaths = new TaskPaths(layout);
    RecordPaths recordPaths = new RecordPaths(layout);
    MarkerPaths markerPaths = new MarkerPaths(layout);
    return new PathComponents(
        layout,
        taskPaths,
        new ScratchPaths(layout, taskPaths),
        recordPaths,
        new CodeReviewPaths(layout, recordPaths),
        markerPaths,
        new OlderPlacements(layout, markerPaths, recordPaths, taskPaths));
  }
}
