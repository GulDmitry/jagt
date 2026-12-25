package dev.jagt.orchestrator.job.host;

import dev.jagt.orchestrator.config.declared.ReleaseFeedProperties;
import lombok.With;

@With
public record TestReleaseFeedPropertiesBuilder(boolean autoUpgrade) {

  public static TestReleaseFeedPropertiesBuilder releaseFeed() {
    return new TestReleaseFeedPropertiesBuilder(false);
  }

  public ReleaseFeedProperties build() {
    return new ReleaseFeedProperties(null, null, autoUpgrade);
  }
}
