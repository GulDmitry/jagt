package dev.jagt.orchestrator.surface.mcp.refusal;

import dev.jagt.orchestrator.flow.view.Refusal;

/** What a failed call tells the agent to do next, read off what the handler threw. */
public final class ToolFailures {

  private ToolFailures() {}

  public static ToolFailure of(Exception thrown) {
    return switch (thrown) {
      case ToolRefusal refusal -> refusal.failure();
      case Refusal _ -> ToolFailure.BUSINESS;
      case IllegalArgumentException _ -> ToolFailure.VALIDATION;
      case IllegalStateException _ -> ToolFailure.BUSINESS;
      case null, default -> ToolFailure.TRANSIENT;
    };
  }
}
