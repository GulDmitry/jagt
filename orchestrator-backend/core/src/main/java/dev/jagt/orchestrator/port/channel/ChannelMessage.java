package dev.jagt.orchestrator.port.channel;

import org.jspecify.annotations.Nullable;

/**
 * One point told to one channel: its id, the task it is about, the title and text for it, and which
 * try of the delivery this is.
 */
public record ChannelMessage(
    String point,
    @Nullable String taskId,
    @Nullable String alias,
    String title,
    String text,
    Attempt attempt) {}
