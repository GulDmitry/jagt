package dev.jagt.orchestrator.config.path;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import lombok.With;
import org.jspecify.annotations.Nullable;

@With
public record TestInstancePropertiesBuilder(
    @Nullable String root,
    @Nullable String data,
    @Nullable String instance,
    @Nullable String stateFile,
    @Nullable String configFile) {

  public static TestInstancePropertiesBuilder instanceProperties() {
    return new TestInstancePropertiesBuilder(null, null, null, null, null);
  }

  public OrchestratorProperties build() {
    return new OrchestratorProperties(
        root,
        configFile,
        stateFile,
        data,
        instance,
        null,
        OrchestratorProperties.defaults().watchdog());
  }
}
