package dev.jagt.orchestrator.adapter.assistant;

import dev.jagt.orchestrator.port.host.layout.MarkerPaths;
import dev.jagt.orchestrator.port.host.layout.OlderPlacements.OlderPlacement;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class OpenCodeGatePlacement {

  static final String FOLDER = "opencode-gate";

  @Bean
  OlderPlacement openCodeGateFolder(MarkerPaths markers) {
    return new OlderPlacement(FOLDER, markers.beside(FOLDER));
  }
}
