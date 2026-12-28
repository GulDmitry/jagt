package dev.jagt.orchestrator.config.declared;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.With;
import org.jspecify.annotations.Nullable;

@JsonIgnoreProperties(ignoreUnknown = true)
@With
public record LoopBreakerConfig(
    @Nullable Integer stalledRounds,
    @Nullable Integer ships,
    @Nullable Integer rounds,
    @Nullable Integer perHour) {

  public static LoopBreakerConfig defaults() {
    return new LoopBreakerConfig(null, null, null, null);
  }

  public int perHourOrDefault() {
    return perHour == null ? 20 : perHour;
  }

  public int roundsOrDefault() {
    return rounds == null ? 3 : rounds;
  }

  public int stalledRoundsOrDefault() {
    return stalledRounds == null ? 3 : stalledRounds;
  }

  public int shipsOrDefault() {
    return ships == null ? 4 : ships;
  }
}
