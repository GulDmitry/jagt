package dev.jagt.orchestrator.service.gate;

import dev.jagt.orchestrator.port.codehost.CodeHostCommands;
import dev.jagt.orchestrator.service.gate.git.GitConfigWrites;
import dev.jagt.orchestrator.service.gate.git.GitPushes;
import dev.jagt.orchestrator.service.gate.git.GitWords;
import dev.jagt.orchestrator.service.gate.hostcli.HostCliLine;
import dev.jagt.orchestrator.task.repo.Remote;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * The shell lines a task may be refused: a line reaching the board or the Master's token, a write
 * to the code host past the push, {@code $'…'} or {@code $"…"} on a git or code-host CLI line, a
 * push that could switch off the hook, a push naming no branch or one not the task's own, a delete
 * of the branch its review request is built on, a force without the lease, a worktree cut by the
 * session itself, a git config write, and a shell loop that sleeps. Detaching a worktree's upstream
 * removes the DEFAULT target and nothing else, so an explicit {@code git push origin dev} still
 * needs refusing. This is a gate on a few lines, not a permission layer. What is read is the
 * command LINE, so a push assembled at runtime is not seen.
 */
@Service
public final class ToolGate {

  private static final Pattern PUSH = Pattern.compile("\\bpush\\b");

  /** The shell decodes escapes inside these, which the line is not read through. */
  private static final Pattern UNREAD_QUOTING = Pattern.compile("\\$['\"]");

  /** git's plumbing writes a remote ref with no pre-push hook. */
  private static final Pattern PLUMBING = Pattern.compile("(send|receive)-pack|http-push");

  private static final Pattern LEASE =
      Pattern.compile("(^|\\s)(--force-with-lease(=\\S+)?)(\\s|$)");
  private static final Pattern HOOK_OFF =
      Pattern.compile(
          "--no-verify|GIT_CONFIG|(?i:core\\.hookspath)"
              + "|alias\\.|--config-env"
              + "|\\benv\\s+(-\\w*[iu]\\b|-(\\s|$)|--ignore-environment|--unset)"
              + "|\\b(sh|bash|zsh|dash|ksh)\\s+-\\w*c\\b|\\beval\\b");

  private final HostCliLine hostCli;
  private final Pattern gitWord;
  private final String hostNames;

  public ToolGate(List<CodeHostCommands> hosts) {
    hostCli = new HostCliLine(hosts);
    List<String> commands = hostCli.commands();
    gitWord = Pattern.compile("(?i)\\b(git|" + String.join("|", commands) + ")\\b");
    hostNames = String.join(" and ", commands);
  }

  /** The board acts as the human, and the token as the Master: neither is a session's to reach. */
  private static Pattern board(int port) {
    return Pattern.compile("(?i):0*%d\\b|master-token|mcp_client\\.js".formatted(port));
  }

  private static String commandOf(String line) {
    return line.replace("\\\n", " ").replace("\\", "").replace("''", "").replace("\"\"", "");
  }

  /**
   * Why a push or a code-host write is refused where jagt pushes the branch and opens the request
   * itself, or empty when the line holds neither.
   */
  public Optional<String> jagtShipRefusal(@Nullable String line) {
    if (line == null) {
      return Optional.empty();
    }
    String command = commandOf(line);
    List<String> segments = List.of(GitWords.SEPARATORS.split(command));
    boolean pushes =
        segments.stream().anyMatch(segment -> GitWords.subcommandIn(segment, "push").isPresent());
    boolean writes = segments.stream().anyMatch(hostCli::writes) || hostCli.writes(command);
    return pushes || writes
        ? Optional.of(
            "jagt refuses a push or a code-host write from here: ship.by is jagt for this task."
                + " Commit, then report CI_POLLING with no request URL; jagt pushes the branch"
                + " and opens the request.")
        : Optional.empty();
  }

  /** Why the line is refused, or empty when it is allowed. */
  public Optional<String> refusal(
      @Nullable String line, @Nullable String taskBranch, int boardPort, Remote remote) {
    if (line == null || taskBranch == null || taskBranch.isBlank()) {
      return Optional.empty();
    }
    String command = commandOf(line);
    String unquotedLine = GitWords.QUOTING.matcher(line).replaceAll("");
    String branch = taskBranch;
    return Stream.<Supplier<Optional<String>>>of(
            () -> reachesBoard(unquotedLine, boardPort),
            () -> writesToHost(command, unquotedLine, branch, remote),
            () -> readsUnquoted(line, unquotedLine),
            () -> skipsPrePush(command, branch, remote),
            () -> cutsWorktree(command),
            () -> GitConfigWrites.refusal(command),
            () -> PollLoops.refusal(line),
            () -> GitPushes.pushRefusal(line, command, branch))
        .map(Supplier::get)
        .flatMap(Optional::stream)
        .findFirst();
  }

  private static @Nullable String leaseIn(String command) {
    Matcher lease = LEASE.matcher(command);
    return lease.find() ? lease.group(2) : null;
  }

  private static Optional<String> reachesBoard(String unquotedLine, int boardPort) {
    if (board(boardPort).matcher(unquotedLine).find()) {
      return Optional.of(
          "jagt refuses a line reaching its board or the Master's token: a session acts"
              + " through its own MCP tools.");
    }
    return Optional.empty();
  }

  private Optional<String> writesToHost(
      String command, String unquotedLine, String taskBranch, Remote remote) {
    if (PLUMBING.matcher(unquotedLine).find()
        || Stream.of(GitWords.SEPARATORS.split(command)).anyMatch(hostCli::writes)
        || hostCli.writes(command)) {
      return Optional.of(
          "jagt refuses writing to the code host from here: "
              + hostNames
              + " only read ("
              + hostCli.readsAllowed()
              + "). "
              + remote.pushAdvice(taskBranch, leaseIn(command)));
    }
    return Optional.empty();
  }

  private Optional<String> readsUnquoted(String line, String unquotedLine) {
    if (UNREAD_QUOTING.matcher(line).find() && gitWord.matcher(unquotedLine).find()) {
      return Optional.of(
          "jagt refuses $'…' and $\"…\" on a "
              + hostNames.replace(" and ", ", ")
              + " or git line: write it in plain quotes.");
    }
    return Optional.empty();
  }

  private static Optional<String> skipsPrePush(String command, String taskBranch, Remote remote) {
    if (PUSH.matcher(command).find()
        && (HOOK_OFF.matcher(command).find()
            || Stream.of(GitWords.SEPARATORS.split(command)).anyMatch(GitPushes::configuresPush))) {
      return Optional.of(
          "jagt refuses a push that could skip its pre-push check. "
              + remote.pushAdvice(taskBranch, leaseIn(command)));
    }
    return Optional.empty();
  }

  private static Optional<String> cutsWorktree(String command) {
    if (Stream.of(GitWords.SEPARATORS.split(command))
        .anyMatch(segment ->
            GitWords.subcommandIn(segment, "worktree")
                .filter(words -> !words.isEmpty() && "add".equals(GitWords.bare(words.get(0))))
                .isPresent())) {
      return Optional.of(
          "jagt refuses creating a worktree from a session: a repository the task lacks is asked"
              + " for with update_agent_status outcome=question and needsProject set to its project"
              + " key (the session's briefing lists the keys).");
    }
    return Optional.empty();
  }
}
