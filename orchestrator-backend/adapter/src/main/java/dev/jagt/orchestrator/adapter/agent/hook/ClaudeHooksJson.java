package dev.jagt.orchestrator.adapter.agent.hook;

import dev.jagt.orchestrator.adapter.agent.HookEndpoint;
import dev.jagt.orchestrator.adapter.agent.SessionHooks;
import java.nio.file.Path;
import tools.jackson.databind.node.ObjectNode;

/** Which of Claude's events mean what is declared in {@code hooks/claude.properties}, not here. */
public final class ClaudeHooksJson {

  private static final int TIMEOUT_SECONDS = 5;

  private ClaudeHooksJson() {}

  public static ObjectNode hooksJson(Path worktree, HookEndpoint hooks) {
    ObjectNode events = ClaudeSettingsJson.JSON.createObjectNode();
    SessionHooks.of("claude")
        .forEach(
            (event, state) -> hook(events, event, hooks.command(worktree, state), TIMEOUT_SECONDS));
    SessionHooks.turnEnd("claude")
        .ifPresent(
            event -> hook(events, event, hooks.command(worktree, "turn-end"), TIMEOUT_SECONDS));
    SessionHooks.promptGate("claude")
        .ifPresent(event ->
            hook(
                events,
                event,
                hooks.promptCommand(worktree),
                HookEndpoint.GATE_SECONDS + TIMEOUT_SECONDS));
    SessionHooks.turnFailure("claude")
        .ifPresent(
            event -> hook(events, event, hooks.command(worktree, "turn-failure"), TIMEOUT_SECONDS));
    SessionHooks.permissionRequest("claude")
        .ifPresent(
            event -> hook(events, event, hooks.command(worktree, "permission"), TIMEOUT_SECONDS));
    SessionHooks.gate("claude")
        .ifPresent(event ->
            hook(events, event, hooks.gateCommand(worktree), TIMEOUT_SECONDS)
                .put("matcher", "Bash|Edit|Write|MultiEdit|NotebookEdit"));
    ObjectNode root = ClaudeSettingsJson.JSON.createObjectNode();
    if (!events.isEmpty()) {
      root.set("hooks", events);
    }
    return root;
  }

  private static ObjectNode hook(ObjectNode events, String event, String command, int timeout) {
    ObjectNode entry = events.putArray(event).addObject();
    entry
        .putArray("hooks")
        .addObject()
        .put("type", "command")
        .put("command", command)
        .put("timeout", timeout);
    return entry;
  }
}
