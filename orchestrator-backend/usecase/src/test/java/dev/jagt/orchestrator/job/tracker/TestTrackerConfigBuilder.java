package dev.jagt.orchestrator.job.tracker;

import dev.jagt.orchestrator.service.ConfigFile.TrackerConfig;
import dev.jagt.orchestrator.service.ConfigFile.TrackerConfig.Event;
import dev.jagt.orchestrator.service.ConfigFile.TrackerConfig.Screen;
import java.util.Map;
import lombok.With;
import org.jspecify.annotations.Nullable;

@With
public record TestTrackerConfigBuilder(
    @Nullable Screen screen, @Nullable Map<String, Event> events) {

  public static TestTrackerConfigBuilder trackerConfig() {
    return new TestTrackerConfigBuilder(null, null);
  }

  public TrackerConfig build() {
    return new TrackerConfig(
        null, null, null, null, null, null, null, null, null, null, null, screen, events);
  }
}
