package dev.jagt.orchestrator.config.declared;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** The release feed's keys, declared for the schema; the default stays where each is read. */
@ConfigurationProperties(prefix = "orchestrator.release-feed")
public record ReleaseFeedProperties(
    @Nullable String kind, @Nullable String url, @Nullable Boolean autoUpgrade) {}
