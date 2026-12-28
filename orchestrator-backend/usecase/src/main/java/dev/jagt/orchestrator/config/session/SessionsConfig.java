package dev.jagt.orchestrator.config.session;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import dev.jagt.orchestrator.config.declared.LoopBreakerConfig;
import java.util.Map;
import lombok.AccessLevel;
import lombok.With;
import org.jspecify.annotations.Nullable;

@With
@JsonInclude(JsonInclude.Include.NON_NULL)
public record SessionsConfig(
    @Nullable AgentConfig agent,
    @With(AccessLevel.NONE) @Nullable WorktreeConfig worktree,
    @Nullable Map<String, RoleConfig> roles,
    @With(AccessLevel.NONE) @Nullable LoopBreakerConfig loopBreaker,
    @JsonProperty("conflictStallMinutes") @Nullable Integer stallMinutes,
    @With(AccessLevel.NONE) @Nullable Integer maxTasks,
    @JsonProperty("sessionMemoryMegabytes") @With(AccessLevel.NONE) @Nullable Integer sessionMb) {}
