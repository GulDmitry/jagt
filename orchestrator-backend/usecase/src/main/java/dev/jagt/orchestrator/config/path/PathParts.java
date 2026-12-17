package dev.jagt.orchestrator.config.path;

import dev.jagt.orchestrator.port.host.Layout;
import dev.jagt.orchestrator.port.host.layout.CodeReviewPaths;
import dev.jagt.orchestrator.port.host.layout.MarkerPaths;
import dev.jagt.orchestrator.port.host.layout.OlderPlacements;
import dev.jagt.orchestrator.port.host.layout.RecordPaths;
import dev.jagt.orchestrator.port.host.layout.ScratchPaths;
import dev.jagt.orchestrator.port.host.layout.TaskPaths;

/** One component of the layout each, read off {@link #components()}. */
@FunctionalInterface
public interface PathParts {

  PathComponents components();

  default Layout layout() {
    return components().layout();
  }

  default TaskPaths taskPaths() {
    return components().taskPaths();
  }

  default ScratchPaths scratchPaths() {
    return components().scratchPaths();
  }

  default RecordPaths recordPaths() {
    return components().recordPaths();
  }

  default CodeReviewPaths codeReviewPaths() {
    return components().codeReviewPaths();
  }

  default MarkerPaths markerPaths() {
    return components().markerPaths();
  }

  default OlderPlacements olderPlacements() {
    return components().olderPlacements();
  }
}
