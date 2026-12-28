package dev.jagt.orchestrator.config.declared;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The keys the environment resolves before or beside binding (a placeholder, the logging profile, a
 * property read at start): declared here for the schema, the default stays where each is read.
 */
@ConfigurationProperties(prefix = "orchestrator")
public record LaunchProperties(
    @Nullable Integer livePort,
    @Nullable String logging,
    @Nullable Boolean startupChecks,
    @Nullable String previousData) {}
