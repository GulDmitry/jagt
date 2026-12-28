package dev.jagt.orchestrator.surface.board.auth;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "orchestrator.auth")
public record AuthProperties(
    @DefaultValue("none") String mode,
    @Nullable String passwordHash,
    @DefaultValue List<String> allowedHosts) {

  @Override
  public String toString() {
    return "AuthProperties[mode=" + mode + "]";
  }

  public Optional<Mode> parsedMode() {
    return Arrays.stream(Mode.values()).filter(m -> m.name().equalsIgnoreCase(mode)).findFirst();
  }

  public boolean loginRequired() {
    return !Mode.NONE.name().equalsIgnoreCase(mode);
  }

  public enum Mode {
    NONE,
    PASSWORD,
    OIDC
  }
}
