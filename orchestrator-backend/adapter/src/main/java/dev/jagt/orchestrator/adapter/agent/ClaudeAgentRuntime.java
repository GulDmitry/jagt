package dev.jagt.orchestrator.adapter.agent;

import dev.jagt.orchestrator.adapter.agent.trust.ClaudeTrust;
import dev.jagt.orchestrator.port.agent.AgentWorktree;
import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.port.assistant.CheckerReader;
import dev.jagt.orchestrator.task.turn.Step;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * {@code CLAUDE.md} symlinks the shared system-knowledge file, read by Claude under its own name;
 * where the repository ships either name, the briefing goes to the never-versioned {@code
 * CLAUDE.local.md}.
 */
@Component
@ConditionalOnProperty(
    name = "orchestrator.agent.cli",
    havingValue = "claude",
    matchIfMissing = true)
@RequiredArgsConstructor
public class ClaudeAgentRuntime extends AbstractAgentRuntime {

  private static final String MEMORY_FILE = "CLAUDE.md";
  private static final String LOCAL_MEMORY_FILE = "CLAUDE.local.md";
  private static final List<String> MODELS = List.of("fable", "opus", "sonnet", "haiku");

  private final ClaudeContext context;

  @Override
  public String displayName() {
    return "Claude";
  }

  @Override
  public String launchCommand(Path worktree, LaunchMode mode) {
    return launchCommand(worktree, mode, "");
  }

  @Override
  public String launchCommand(Path worktree, LaunchMode mode, String model) {
    return launchCommand(worktree, mode, model, ClaudeLaunchCommands.startPrompt(context));
  }

  @Override
  public String launchCommand(
      Path worktree, LaunchMode mode, String model, @Nullable String prompt) {
    return ClaudeLaunchCommands.launch(context, worktree, model, prompt);
  }

  @Override
  public String workspaceCommand(
      Path root, String model, String prompt, CheckerReader.Workspace reach) {
    return ClaudeLaunchCommands.workspace(context, root, model, prompt, reach);
  }

  /**
   * `--continue` exits where the worktree holds no conversation, so there the session starts
   * afresh.
   */
  @Override
  public String reviveCommand(Path worktree) {
    return sessionLogOf(worktree).isEmpty()
        ? launchCommand(worktree, LaunchMode.WORK)
        : ClaudeLaunchCommands.revive(context, worktree);
  }

  /**
   * The prompt cache lifetime, documented at
   * https://code.claude.com/docs/en/prompt-caching#cache-lifetime.
   */
  @Override
  public boolean pastCacheLifetime(long lastActiveMillis, Duration cacheLifetime) {
    return !cacheLifetime.isZero()
        && context.clock().millis() - lastActiveMillis > cacheLifetime.toMillis();
  }

  @Override
  public Optional<String> conversationTail(Path worktree, int maxChars, Set<String> typedByJagt) {
    return ClaudeTranscripts.tail(
        ClaudeTranscripts.projectsDir(context.host()),
        worktree,
        maxChars,
        withBriefLines(typedByJagt));
  }

  @Override
  public List<String> models() {
    return MODELS;
  }

  @Override
  public List<String> tiers() {
    return List.of("sonnet", "opus");
  }

  @Override
  public Optional<Path> sessionLogOf(Path worktree) {
    return ClaudeTranscripts.newestLog(ClaudeTranscripts.projectsDir(context.host()), worktree);
  }

  @Override
  public Optional<String> draft(String screen) {
    return ClaudeScreen.draft(screen);
  }

  @Override
  public boolean working(String screen) {
    return ClaudeScreen.working(screen);
  }

  @Override
  public Optional<String> unansweredPrompt(String screen) {
    return ClaudeScreen.unansweredPrompt(screen);
  }

  @Override
  public Optional<List<String>> humanSaid(Path worktree, Set<String> typedByJagt) {
    return ClaudeTranscripts.humanSaid(
        ClaudeTranscripts.projectsDir(context.host()), worktree, withBriefLines(typedByJagt));
  }

  @Override
  public boolean humanExchangeOpen(Path worktree, Set<String> typedByJagt) {
    return ClaudeTranscripts.humanExchangeOpen(
        ClaudeTranscripts.projectsDir(context.host()), worktree, withBriefLines(typedByJagt));
  }

  private Set<String> withBriefLines(Set<String> typedByJagt) {
    Set<String> cut = new HashSet<>(typedByJagt);
    cut.add(context.brief().line(Step.START));
    cut.add(context.brief().line(Step.REVIVE));
    return cut;
  }

  @Override
  public boolean readsWhatTheHumanTyped() {
    return true;
  }

  @Override
  public OptionalLong lastSessionActivity(Path worktree) {
    return OptionalLong.of(
        ClaudeTranscripts.lastEntryMillis(ClaudeTranscripts.projectsDir(context.host()), worktree));
  }

  @Override
  public Path systemKnowledgeFile(Path worktree) {
    if (rootNamesFree(worktree)) {
      return worktree.resolve(KNOWLEDGE_FILE);
    }
    Path local = worktree.resolve(LOCAL_MEMORY_FILE);
    if (broughtByCheckout(local)) {
      throw new IllegalStateException(
          "Cannot brief the agent: the repository ships "
              + LOCAL_MEMORY_FILE
              + " as well as its own memory file, so jagt has no name left to write.");
    }
    return local;
  }

  /**
   * The root memory file is jagt's own alias only where the root names were free when it briefed.
   */
  @Override
  public Path briefedFile(Path worktree) {
    return Files.isSymbolicLink(worktree.resolve(MEMORY_FILE))
        ? worktree.resolve(KNOWLEDGE_FILE)
        : worktree.resolve(LOCAL_MEMORY_FILE);
  }

  /**
   * The memory-file names are absent on purpose: jagt only ever takes one the checkout left free.
   */
  @Override
  public List<String> generatedFiles() {
    return List.of(".mcp.json", ".claude/settings.local.json");
  }

  @Override
  public List<String> projectAgentFiles() {
    return List.of(KNOWLEDGE_FILE, MEMORY_FILE);
  }

  @Override
  public List<String> statusExclusions() {
    return List.of(".mcp.json", ".claude/", MEMORY_FILE, LOCAL_MEMORY_FILE);
  }

  @Override
  protected void wireAgent(AgentWorktree worktree) {
    write(
        worktree.path().resolve(".mcp.json"),
        ClaudeSettingsJson.mcpJson(
            context.endpoints().mcp().url(), McpEndpoint.callerHeaderValue(worktree.path())));
    if (rootNamesFree(worktree.path())) {
      symlink(worktree.path().resolve(MEMORY_FILE), worktree.path().resolve(KNOWLEDGE_FILE));
    }
    write(
        worktree.path().resolve(".claude").resolve("settings.local.json"),
        ClaudeSettingsJson.settingsJson(
            context.claude().outputStyle(),
            context.claude().disabledPlugins(),
            Stream.concat(
                    worktree.allowedTools().stream(),
                    ClaudeSettingsJson.editRules(worktree.sandbox()))
                .toList(),
            ClaudeHooksJson.hooksJson(worktree.path(), context.endpoints().hooks()),
            ClaudeSettingsJson.sandboxJson(worktree.sandbox())));
    ClaudeTrust.accept(ClaudeTrust.configFile(context.host()), worktree.path());
  }

  /**
   * The pair is one layout: neither the alias nor the file it points at is any use without the
   * other.
   */
  private static boolean rootNamesFree(Path worktree) {
    return !broughtByCheckout(worktree.resolve(KNOWLEDGE_FILE))
        && !broughtByCheckout(worktree.resolve(MEMORY_FILE));
  }

  @Override
  public Admission admit(Path worktree, Path directory) {
    return ClaudeAdmission.admit(worktree, directory);
  }

  @Override
  public void beforeLaunch(Path worktree) {
    ClaudeTrust.reaccept(ClaudeTrust.configFile(context.host()), worktree);
  }

  @Override
  public void retireWorktree(Path worktree) {
    ClaudeTrust.forget(ClaudeTrust.configFile(context.host()), worktree);
  }

  @Override
  public String compactedStart() {
    return SessionTexts.compactedStart("claude");
  }

  @Override
  public String rateLimitError() {
    return SessionTexts.rateLimitError("claude");
  }

  @Override
  public Set<String> continuingEnds() {
    return SessionTexts.continuingEnds("claude");
  }

  @Override
  public String refusedTurnEnd(String reason) {
    return ClaudeSettingsJson.JSON
        .createObjectNode()
        .put("decision", "block")
        .put("reason", reason)
        .toString();
  }

  @Override
  public String blockedPrompt(String reason) {
    return refusedTurnEnd(reason);
  }

  @Override
  public String toldTheHuman(String line) {
    return ClaudeSettingsJson.JSON.createObjectNode().put("systemMessage", line).toString();
  }

  @Override
  public Optional<String> shellEscape() {
    return Optional.of("!");
  }
}
