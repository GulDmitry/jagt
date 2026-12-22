package dev.jagt.orchestrator.config.path;

import dev.jagt.orchestrator.port.host.Layout;
import dev.jagt.orchestrator.port.host.layout.CodeReviewPaths;
import dev.jagt.orchestrator.port.host.layout.Instance;
import dev.jagt.orchestrator.port.host.layout.MarkerPaths;
import dev.jagt.orchestrator.port.host.layout.OlderPlacements;
import dev.jagt.orchestrator.port.host.layout.RecordPaths;
import dev.jagt.orchestrator.port.host.layout.ScratchPaths;
import dev.jagt.orchestrator.port.host.layout.TaskPaths;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class PathsWiring {

  @Bean
  public Instance instance(OrchestratorPaths paths) {
    return paths.instance();
  }

  @Bean
  public Layout layout(OrchestratorPaths paths) {
    return paths.layout();
  }

  @Bean
  public TaskPaths taskPaths(OrchestratorPaths paths) {
    return paths.taskPaths();
  }

  @Bean
  public ScratchPaths scratchPaths(OrchestratorPaths paths) {
    return paths.scratchPaths();
  }

  @Bean
  public RecordPaths recordPaths(OrchestratorPaths paths) {
    return paths.recordPaths();
  }

  @Bean
  public CodeReviewPaths codeReviewPaths(OrchestratorPaths paths) {
    return paths.codeReviewPaths();
  }

  @Bean
  public MarkerPaths markerPaths(OrchestratorPaths paths) {
    return paths.markerPaths();
  }

  @Bean
  public OlderPlacements olderPlacements(OrchestratorPaths paths) {
    return paths.olderPlacements();
  }
}
