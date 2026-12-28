package dev.jagt.orchestrator.config.session;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.With;
import org.jspecify.annotations.Nullable;

/** A checker's options live in its role folder; jagt.yml says only whether it is on. */
@JsonIgnoreProperties(ignoreUnknown = true)
@With
public record RoleConfig(@Nullable Boolean enabled, @Nullable String model) {

  public static RoleConfig defaults() {
    return new RoleConfig(null, null);
  }

  public boolean enabledOrDefault() {
    return enabled != null && enabled;
  }

  public String modelOrInherited() {
    return model == null ? "" : model.strip();
  }
}
