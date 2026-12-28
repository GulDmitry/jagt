package dev.jagt.orchestrator.config.outside;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import dev.jagt.orchestrator.config.declared.WrittenDurations;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.AccessLevel;
import lombok.With;
import org.jspecify.annotations.Nullable;

/** Where points are told: the channels, and the routes that send a point to them. */
@JsonIgnoreProperties(ignoreUnknown = true)
@With
public record NotificationsConfig(
    @Nullable Map<String, ChannelDef> channels,
    @Nullable Map<String, List<RouteDef>> points,
    @With(AccessLevel.NONE) @Nullable Map<String, StopDef> stops) {

  public static NotificationsConfig defaults() {
    return new NotificationsConfig(null, null, null);
  }

  public Map<String, StopDef> stopDefs() {
    return stops == null ? Map.of() : stops;
  }

  public Map<String, ChannelDef> channelDefs() {
    return channels == null ? Map.of() : channels;
  }

  public Map<String, List<RouteDef>> routeDefs() {
    return points == null ? Map.of() : points;
  }

  /**
   * One place a point is told: its kind and what the kind needs. A secret's environment variable
   * and a command are another kind's; a model call's are {@code prompt} (a file beside {@code
   * jagt.yml}), {@code tools} (MCP server names), {@code timeout} (as {@code 10m}), {@code model}
   * and {@code effort}.
   */
  @JsonIgnoreProperties(ignoreUnknown = true)
  public record ChannelDef(
      @Nullable String kind,
      @Nullable String webhookEnv,
      @Nullable List<String> command,
      @Nullable String prompt,
      @Nullable List<String> tools,
      @Nullable String timeout,
      @Nullable String model,
      @Nullable String effort) {}

  /**
   * One point told to one channel; an unset title or text is empty. {@code when} maps a placeholder
   * to {@code present}, {@code absent} or a value; {@code expires} is how long a retry may go on.
   */
  @JsonIgnoreProperties(ignoreUnknown = true)
  public record RouteDef(
      @Nullable String channel,
      @Nullable String title,
      @Nullable String text,
      @Nullable Map<String, String> when,
      @Nullable String expires) {

    public Map<String, String> whenEntries() {
      return when == null ? Map.of() : when;
    }

    /** The written window, or empty where none is written or it is no positive duration. */
    public Optional<Duration> expiresWindow() {
      return Optional.ofNullable(expires)
          .map(text -> WrittenDurations.parsed(text, Duration.ZERO))
          .filter(Duration::isPositive);
    }
  }

  /** Who can end the stops of one reason. */
  @JsonIgnoreProperties(ignoreUnknown = true)
  public record StopDef(@Nullable String role) {}
}
