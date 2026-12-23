package dev.jagt.orchestrator.job.tracker;

import dev.jagt.orchestrator.service.ConfigFile.TrackerConfig;
import dev.jagt.orchestrator.service.ConfigFile.TrackerConfig.Screen;
import lombok.With;
import org.jspecify.annotations.Nullable;

@With
public record TestTrackerConfigBuilder(@Nullable Screen screen) {

  public static TestTrackerConfigBuilder trackerConfig() {
    return new TestTrackerConfigBuilder(null);
  }

  public TrackerConfig build() {
    return new TrackerConfig(
        null, null, null, null, null, null, null, null, null, null, null, screen);
  }
}
