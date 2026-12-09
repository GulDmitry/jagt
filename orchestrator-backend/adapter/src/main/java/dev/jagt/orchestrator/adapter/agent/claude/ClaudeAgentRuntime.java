package dev.jagt.orchestrator.adapter.agent.claude;

import dev.jagt.orchestrator.port.agent.AgentRuntime;
import dev.jagt.orchestrator.port.agent.AgentWorktree;
import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.port.assistant.CheckerReader;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

/**
 * Claude's identity, and every role it plays by delegating to the class holding it, while {@link
 * AgentRuntime} still extends the roles.
 */
@Component
@Primary
@ConditionalOnProperty(
    name = "orchestrator.agent.cli",
    havingValue = "claude",
    matchIfMissing = true)
@RequiredArgsConstructor
public class ClaudeAgentRuntime implements AgentRuntime {

  private static final List<String> MODELS = List.of("fable", "opus", "sonnet", "haiku");
  private static final List<String> TIERS = List.of("sonnet", "opus");

  private final ClaudeLaunch launch;
  private final ClaudeProvisioning provisioning;
  private final ClaudeFiles files;
  private final ClaudeSessionRoles session;

  @Override
  public String displayName() {
    return "Claude";
  }

  @Override
  public List<String> models() {
    return MODELS;
  }

  @Override
  public List<String> tiers() {
    return TIERS;
  }

  @Override
  public String launchCommand(Path worktree, LaunchMode mode) {
    return launch.launchCommand(worktree, mode);
  }

  @Override
  public String launchCommand(Path worktree, LaunchMode mode, String model) {
    return launch.launchCommand(worktree, mode, model);
  }

  @Override
  public String launchCommand(
      Path worktree, LaunchMode mode, String model, @Nullable String prompt) {
    return launch.launchCommand(worktree, mode, model, prompt);
  }

  @Override
  public String workspaceCommand(
      Path root, String model, String prompt, CheckerReader.Workspace reach) {
    return launch.workspaceCommand(root, model, prompt, reach);
  }

  @Override
  public String reviveCommand(Path worktree) {
    return launch.reviveCommand(worktree);
  }

  @Override
  public void beforeLaunch(Path worktree) {
    launch.beforeLaunch(worktree);
  }

  @Override
  public Optional<String> shellEscape() {
    return launch.shellEscape();
  }

  @Override
  public void provisionWorktree(AgentWorktree worktree) {
    provisioning.provisionWorktree(worktree);
  }

  @Override
  public Admission admit(Path worktree, Path directory) {
    return provisioning.admit(worktree, directory);
  }

  @Override
  public void retireWorktree(Path worktree) {
    provisioning.retireWorktree(worktree);
  }

  @Override
  public Path systemKnowledgeFile(Path worktree) {
    return files.systemKnowledgeFile(worktree);
  }

  @Override
  public Path briefedFile(Path worktree) {
    return files.briefedFile(worktree);
  }

  @Override
  public List<String> generatedFiles() {
    return files.generatedFiles();
  }

  @Override
  public List<String> projectAgentFiles() {
    return files.projectAgentFiles();
  }

  @Override
  public List<String> statusExclusions() {
    return files.statusExclusions();
  }

  @Override
  public Optional<String> draft(String screen) {
    return session.screen().draft(screen);
  }

  @Override
  public boolean working(String screen) {
    return session.screen().working(screen);
  }

  @Override
  public Optional<String> unansweredPrompt(String screen) {
    return session.screen().unansweredPrompt(screen);
  }

  @Override
  public Optional<Path> sessionLogOf(Path worktree) {
    return session.transcript().sessionLogOf(worktree);
  }

  @Override
  public Optional<List<String>> humanSaid(Path worktree, Set<String> typedByJagt) {
    return session.transcript().humanSaid(worktree, typedByJagt);
  }

  @Override
  public boolean humanExchangeOpen(Path worktree, Set<String> typedByJagt) {
    return session.transcript().humanExchangeOpen(worktree, typedByJagt);
  }

  @Override
  public boolean readsWhatTheHumanTyped() {
    return session.transcript().readsWhatTheHumanTyped();
  }

  @Override
  public boolean pastCacheLifetime(long lastActiveMillis, Duration cacheLifetime) {
    return session.transcript().pastCacheLifetime(lastActiveMillis, cacheLifetime);
  }

  @Override
  public OptionalLong lastSessionActivity(Path worktree) {
    return session.transcript().lastSessionActivity(worktree);
  }

  @Override
  public Optional<String> conversationTail(Path worktree, int maxChars, Set<String> typedByJagt) {
    return session.transcript().conversationTail(worktree, maxChars, typedByJagt);
  }

  @Override
  public String compactedStart() {
    return session.words().compactedStart();
  }

  @Override
  public String rateLimitError() {
    return session.words().rateLimitError();
  }

  @Override
  public Set<String> continuingEnds() {
    return session.words().continuingEnds();
  }

  @Override
  public String refusedTurnEnd(String reason) {
    return session.words().refusedTurnEnd(reason);
  }

  @Override
  public String blockedPrompt(String reason) {
    return session.words().blockedPrompt(reason);
  }

  @Override
  public String toldTheHuman(String line) {
    return session.words().toldTheHuman(line);
  }
}
