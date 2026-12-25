package dev.jagt.orchestrator.config.declared;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The keys that pick a driver, each read by {@code @ConditionalOnProperty} before any record binds:
 * the record declares them for the schema, and the default stays where the condition names it.
 */
@ConfigurationProperties(prefix = "orchestrator")
public record SeamChoices(
    @Nullable String containers,
    @Nullable String editor,
    @Nullable String multiplexer,
    @Nullable String notifier,
    @Nullable String supervisor,
    @Nullable String terminal) {}
