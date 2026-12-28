package dev.jagt.orchestrator.config.review;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.jspecify.annotations.Nullable;

@JsonIgnoreProperties(ignoreUnknown = true)
public record DeployConfig(@Nullable Boolean onApproval, @Nullable Boolean requireApproval) {

  public static DeployConfig defaults() {
    return new DeployConfig(null, null);
  }

  public boolean onApprovalOrDefault() {
    return onApproval != null && onApproval;
  }

  public boolean requireApprovalOrDefault() {
    return requireApproval != null && requireApproval;
  }
}
