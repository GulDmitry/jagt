package dev.jagt.orchestrator.config.outside;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AccessLevel;
import lombok.With;
import org.jspecify.annotations.Nullable;

@With
@JsonInclude(JsonInclude.Include.NON_NULL)
public record OutsideConfig(
    @Nullable TrackerConfig tracker,
    @Nullable String codeHost,
    @With(AccessLevel.NONE) @Nullable String codeHostMcpServer,
    @Nullable NotificationsConfig notifications,
    @With(AccessLevel.NONE) @Nullable JobsConfig jobs) {}
