package dev.jagt.orchestrator.config.declared;

import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * How a running backend behaves, declared for the schema; the default stays where each key is read.
 */
@ConfigurationProperties(prefix = "orchestrator")
public record RunProperties(
    @Nullable List<String> agentAllowedTools,
    @Nullable Boolean interactionLog,
    @Nullable String keepAwake,
    @Nullable String onStop) {}
