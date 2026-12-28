package dev.jagt.orchestrator.config.review;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AccessLevel;
import lombok.With;
import org.jspecify.annotations.Nullable;

@With
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ReviewingConfig(
    @Nullable CodeReviewConfig codeReview,
    @Nullable AutoReviewConfig autoReview,
    @JsonProperty("master") @Nullable ArbiterConfig arbiter,
    @With(AccessLevel.NONE) @Nullable DeployConfig deploy) {}
