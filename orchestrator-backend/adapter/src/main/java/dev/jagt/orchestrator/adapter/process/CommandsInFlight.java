package dev.jagt.orchestrator.adapter.process;

import dev.jagt.orchestrator.adapter.host.RunningProcesses;
import dev.jagt.orchestrator.task.session.Session;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * The command an agent runs for a tool: a process below it that started after its last sign. A
 * helper the agent started earlier, a language server or an MCP server, is no command.
 */
public final class CommandsInFlight {

  /** The clock a process start is read on is coarser than a sign's. */
  private static final long START_SLACK_MS = 2_000;

  private static final String UNNAMED = "process";

  private CommandsInFlight() {}

  /**
   * Its start is the oldest process's, so the age is the tool's; its name the oldest leaf's, the
   * command itself and not the shell that ran it.
   */
  public static Optional<Session.Command> under(List<Long> roots, long sinceMillis) {
    if (sinceMillis <= 0) {
      return Optional.empty();
    }
    List<Started> started =
        roots.stream()
            .flatMap(pid -> RunningProcesses.handle(pid).stream())
            .flatMap(ProcessHandle::descendants)
            .flatMap(handle ->
                handle.info().startInstant().stream()
                    .map(instant -> new Started(handle, instant.toEpochMilli())))
            .filter(each -> each.startedAt() >= sinceMillis - START_SLACK_MS)
            .sorted(Comparator.comparingLong(Started::startedAt))
            .toList();
    return started.stream()
        .filter(each -> each.handle().children().findAny().isEmpty())
        .findFirst()
        .or(() -> started.stream().findFirst())
        .map(named ->
            new Session.Command(executable(named.handle()), started.getFirst().startedAt()));
  }

  private static String executable(ProcessHandle handle) {
    return handle
        .info()
        .command()
        .map(Path::of)
        .map(Path::getFileName)
        .map(Path::toString)
        .orElse(UNNAMED);
  }

  private record Started(ProcessHandle handle, long startedAt) {}
}
