package dev.jagt.orchestrator.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.jspecify.annotations.Nullable;

@JsonIgnoreProperties(ignoreUnknown = true)
public record VisualizeConfig(@Nullable Boolean enabled) {

  public static VisualizeConfig defaults() {
    return new VisualizeConfig(null);
  }

  public boolean enabledOrDefault() {
    return enabled != null && enabled;
  }
}
