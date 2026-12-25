package dev.jagt.orchestrator.adapter.channel;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** The banner tools' commands, declared for the schema; the default stays where each is read. */
// A component is the jagt.yml key spelt out, so PMD's name length cannot shorten it.
@SuppressWarnings("PMD.LongVariable")
@ConfigurationProperties(prefix = "orchestrator")
public record NotifierCommands(
    @Nullable String notifySendCommand, @Nullable String terminalNotifierCommand) {}
