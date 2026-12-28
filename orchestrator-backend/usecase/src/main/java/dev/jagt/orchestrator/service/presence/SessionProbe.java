package dev.jagt.orchestrator.service.presence;

import dev.jagt.orchestrator.config.source.ConfigSource;
import dev.jagt.orchestrator.flow.session.SessionSign;
import dev.jagt.orchestrator.port.terminal.WindowScreen;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.OneLine;
import dev.jagt.orchestrator.service.SessionScreens;
import dev.jagt.orchestrator.service.session.SessionRoles;
import dev.jagt.orchestrator.service.worktree.FileStamps;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.session.Session;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Objects;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/** What can be read of a task's session without a hook, none of it costing a token. */
@Component
@RequiredArgsConstructor
@Slf4j
public class SessionProbe {

  private final ConfigService configService;
  private final SessionScreens sessions;
  private final SessionRoles roles;
  private final DowntimeRecord downtimes;

  /** Read per run, so a changed interval applies without a restart. */
  public Duration every() {
    return Duration.ofSeconds(config().agent().probeSecondsOrDefault());
  }

  /**
   * Never allowed to fail: one read is asked on the scheduler's own thread, where a throw strands
   * the job rather than skipping a run, and the file is unreadable for exactly as long as a human
   * takes to save it.
   */
  private ConfigFile config() {
    try {
      return configService.load();
    } catch (ConfigSource.Unreadable _) {
      return ConfigFile.defaults();
    }
  }

  /**
   * The window's process is read on every look, as nothing else tells a dead one; what it printed
   * costs a second spawn and is asked only once the free signs read stale.
   */
  public SessionSign.Read read(String taskId, TaskState task, long staleMs, long now) {
    long log = ownLog(task);
    Optional<WindowScreen.WindowState> process = WindowFound.of(sessions.windowState(taskId));
    if (process.filter(WindowScreen.WindowState.AGENT_RUNNING::equals).isEmpty()) {
      return new SessionSign.Read(
          gone(process), 0, log, task.standing().lastActiveAt(), staleMs, exitTail(taskId), null);
    }
    Session session = task.work().session();
    Session.Halt halt = session.halt();
    long lastSign =
        Math.max(
            Math.max(task.standing().lastActiveAt(), log),
            Math.max(session.movedAt(), halt == null ? 0 : halt.at()));
    boolean verdictStands = halt != null && halt.kind() != Session.Halt.Kind.IDLE;
    boolean recent = now - lastSign - downtimes.overlap(lastSign, now) < staleMs;
    long printed =
        verdictStands || recent ? 0 : WindowFound.of(sessions.printedAt(taskId)).orElse(0L);
    long staleAfter = staleMs + downtimes.overlap(Math.max(lastSign, printed), now);
    return new SessionSign.Read(
        Session.Window.State.RUNNING,
        printed,
        log,
        task.standing().lastActiveAt(),
        staleAfter,
        null,
        running(taskId, session, lastSign));
  }

  /**
   * A command in flight needs a turn the session began and no halt standing: before its first
   * prompt the agent's own helpers start too, and after a turn ends a command left behind is no
   * tool.
   */
  private SessionSign.Read.@Nullable Running running(
      String taskId, Session session, long lastSign) {
    if (session.workStartedAt() == 0 || session.halt() != null) {
      return null;
    }
    Reading<Session.Command> command = sessions.agentCommand(taskId, lastSign);
    if (command instanceof Reading.Read<Session.Command>(Session.Command running)) {
      return new SessionSign.Read.Running(running, hangAfterMillis());
    }
    if (!(command instanceof Reading.Gone<Session.Command>)) {
      log.atWarn()
          .setMessage("command unread")
          .addKeyValue("task", taskId)
          .addKeyValue("cause", command.words())
          .addKeyValue("effect", "the read carries no command in flight")
          .log();
    }
    return null;
  }

  private long hangAfterMillis() {
    return config().agent().commandHangOrDefault().toMillis();
  }

  private static Session.Window.State gone(Optional<WindowScreen.WindowState> process) {
    return process.isEmpty() ? Session.Window.State.MISSING : Session.Window.State.DEAD_SHELL;
  }

  /**
   * What the agent printed on its way out; a window that cannot be captured only costs the words.
   */
  private @Nullable String exitTail(String taskId) {
    ExitTail tail = capturedTail(taskId);
    if (tail instanceof ExitTail.Unread unread) {
      log.atWarn()
          .setMessage("exit tail unread")
          .addKeyValue("task", taskId)
          .addKeyValue("cause", unread.cause())
          .addKeyValue("effect", "the read carries no words of the exit")
          .log();
    }
    return tail instanceof ExitTail.Printed printed ? printed.words() : null;
  }

  private ExitTail capturedTail(String taskId) {
    Reading<String> tail = sessions.exitTail(taskId);
    if (tail instanceof Reading.Read<String>(String printed) && !printed.isBlank()) {
      return new ExitTail.Printed(Objects.requireNonNull(OneLine.clipped(printed)));
    }
    boolean nothingPrinted =
        tail instanceof Reading.Read<String> || tail instanceof Reading.Gone<String>;
    return nothingPrinted ? new ExitTail.Silent() : new ExitTail.Unread(tail.words());
  }

  /**
   * The LATER of what a session named and what the runtime finds. Preferring the named file would
   * freeze the sign the moment a session is cleared or resumed, the work having moved to a new
   * file.
   */
  private long ownLog(TaskState task) {
    String named = task.work().session().log();
    String worktree = task.placement().worktreePath();
    long derived =
        worktree == null || worktree.isBlank()
            ? 0
            : roles.of(task).transcript().lastSessionActivity(Path.of(worktree))
                    instanceof Reading.Read<Long>(Long millis)
                ? millis
                : 0;
    return Math.max(derived, named == null ? 0 : FileStamps.modified(Path.of(named)));
  }

  /** Exactly one of three: what the window printed, nothing, or a window that could not be read. */
  private sealed interface ExitTail {

    record Printed(String words) implements ExitTail {}

    record Silent() implements ExitTail {}

    record Unread(String cause) implements ExitTail {}
  }

  /** What a session's harness says about it; a turn ending says only that a turn ended. */
  public enum State {
    GONE,
    FAILED,
    IDLE,
    WORKING
  }
}
