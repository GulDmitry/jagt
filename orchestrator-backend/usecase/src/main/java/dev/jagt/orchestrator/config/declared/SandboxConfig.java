package dev.jagt.orchestrator.config.declared;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import dev.jagt.orchestrator.port.agent.Sandbox;
import java.nio.file.Path;
import java.util.List;
import lombok.AccessLevel;
import lombok.With;
import org.jspecify.annotations.Nullable;

/**
 * Both lists add to what jagt always allows; neither replaces it. {@code allowedDomains} is the
 * whole list of hosts a session reaches, unset: every host; the two switches default on.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@With
public record SandboxConfig(
    @Nullable Boolean enabled,
    @Nullable List<String> allowWrite,
    @Nullable List<String> excludedCommands,
    @With(AccessLevel.NONE) @Nullable List<String> allowedDomains,
    @With(AccessLevel.NONE) @Nullable Boolean outsideAllowed,
    @With(AccessLevel.NONE) @Nullable Boolean weakNetwork) {

  public static SandboxConfig defaults() {
    return new SandboxConfig(null, null, null, null, null, null);
  }

  public List<String> allowedDomainsOrEvery() {
    return allowedDomains == null
        ? Sandbox.EVERY_DOMAIN
        : allowedDomains.stream().map(String::strip).filter(domain -> !domain.isEmpty()).toList();
  }

  public boolean outsideAllowedOrDefault() {
    return outsideAllowed == null || outsideAllowed;
  }

  public boolean weakNetworkOrDefault() {
    return weakNetwork == null || weakNetwork;
  }

  public boolean enabledOrDefault() {
    return enabled != null && enabled;
  }

  public List<String> allowWriteOrEmpty() {
    return allowWrite == null ? List.of() : allowWrite;
  }

  public List<Path> allowWritePaths(Path home) {
    return allowWriteOrEmpty().stream()
        .map(String::strip)
        .map(entry ->
            "~".equals(entry)
                ? home
                : entry.startsWith("~/") ? home.resolve(entry.substring(2)) : Path.of(entry))
        .toList();
  }

  public List<String> excludedCommandsOrEmpty() {
    return excludedCommands == null ? List.of() : excludedCommands;
  }
}
