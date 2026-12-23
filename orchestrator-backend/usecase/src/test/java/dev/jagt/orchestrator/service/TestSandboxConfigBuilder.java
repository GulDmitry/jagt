package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.service.ConfigFile.SandboxConfig;
import java.util.List;
import lombok.With;
import org.jspecify.annotations.Nullable;

@With
public record TestSandboxConfigBuilder(
    @Nullable List<String> allowedDomains,
    @Nullable Boolean outsideAllowed,
    @Nullable Boolean weakNetwork) {

  public static TestSandboxConfigBuilder sandboxConfig() {
    return new TestSandboxConfigBuilder(null, null, null);
  }

  public SandboxConfig build() {
    return new SandboxConfig(true, null, null, allowedDomains, outsideAllowed, weakNetwork);
  }
}
