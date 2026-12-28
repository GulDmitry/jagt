package dev.jagt.orchestrator.config.session;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.jspecify.annotations.Nullable;

@JsonIgnoreProperties(ignoreUnknown = true)
public record VisualizeConfig(@Nullable Boolean enabled, @Nullable String diagramCheck) {

  public static final String MERMAID = "mermaid";
  public static final String NONE = "none";

  public static VisualizeConfig defaults() {
    return new VisualizeConfig(null, null);
  }

  public boolean enabledOrDefault() {
    return enabled != null && enabled;
  }

  public boolean diagramCheckedOrDefault() {
    return !NONE.equals(diagramCheck);
  }

  public boolean diagramCheckNamed() {
    return diagramCheck == null || MERMAID.equals(diagramCheck) || NONE.equals(diagramCheck);
  }
}
