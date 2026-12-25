package dev.jagt.orchestrator.config.declared;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Where an agent session reaches jagt, declared for the schema; unset, each address follows the
 * running port where it is read.
 */
@ConfigurationProperties(prefix = "orchestrator")
public record EndpointProperties(
    @Nullable String mcpUrl, @Nullable String hookUrl, @Nullable String gateUrl) {}
