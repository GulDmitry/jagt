package dev.jagt.orchestrator.config.session;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.jspecify.annotations.Nullable;

@JsonIgnoreProperties(ignoreUnknown = true)
public record DiagnoseConfig(@Nullable Boolean enabled) {

  public static DiagnoseConfig defaults() {
    return new DiagnoseConfig(null);
  }

  public boolean enabledOrDefault() {
    return enabled != null && enabled;
  }
}
