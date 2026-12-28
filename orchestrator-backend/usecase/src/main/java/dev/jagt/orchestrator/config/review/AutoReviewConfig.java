package dev.jagt.orchestrator.config.review;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.With;
import org.jspecify.annotations.Nullable;

/** The numbers only; {@code AutoReviewCadence} is the policy that reads them. */
@JsonIgnoreProperties(ignoreUnknown = true)
@With
public record AutoReviewConfig(
    @Nullable Boolean enabled,
    @Nullable Integer windowHours,
    @JsonProperty("minIntervalMinutes") @Nullable Integer minMinutes,
    @JsonProperty("maxIntervalMinutes") @Nullable Integer maxMinutes,
    @JsonProperty("waitingMaxIntervalMinutes") @Nullable Integer waitMaxMinutes) {

  public static AutoReviewConfig defaults() {
    return new AutoReviewConfig(null, null, null, null, null);
  }

  public boolean enabledOrDefault() {
    return enabled != null && enabled;
  }

  public int windowHoursOrDefault() {
    return windowHours == null ? 24 : windowHours;
  }

  public int minIntervalMinutesOrDefault() {
    return minMinutes == null ? 10 : minMinutes;
  }

  public int maxIntervalMinutesOrDefault() {
    int min = minIntervalMinutesOrDefault();
    return maxMinutes == null ? Math.max(60, min) : maxMinutes;
  }

  public int waitingMaxIntervalMinutesOrDefault() {
    int max = maxIntervalMinutesOrDefault();
    return waitMaxMinutes == null ? Math.max(60, max) : waitMaxMinutes;
  }
}
