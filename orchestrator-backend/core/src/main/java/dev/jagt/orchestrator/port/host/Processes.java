package dev.jagt.orchestrator.port.host;

import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.task.observe.Reading;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * Running a command on this machine. Declared here because the shape of "run it and wait" is the
 * same everywhere while the way a process is DETACHED — a session, a process group — is not.
 */
public interface Processes {

  Result run(@Nullable Path workingDir, Duration timeout, List<String> command);

  Result run(
      @Nullable Path workingDir, Duration timeout, Map<String, String> env, List<String> command);

  /** As above, with {@code stdin} written to the command's input and then closed. */
  Result run(
      @Nullable Path workingDir,
      Duration timeout,
      Map<String, String> env,
      String stdin,
      List<String> command);

  /**
   * As {@link #run(Path, Duration, List)}, its stdout cut at {@code maxStdoutChars}: an
   * implementation able to stops reading there and reports exit 0 for an end the bound forced.
   */
  default Result runBounded(
      @Nullable Path workingDir, Duration timeout, int maxStdoutChars, List<String> command) {
    Result whole = run(workingDir, timeout, command);
    return whole.stdout().length() <= maxStdoutChars
        ? whole
        : new Result(0, whole.stdout().substring(0, maxStdoutChars), whole.stderr());
  }

  /**
   * Starts a command whose input and output the caller holds; it ends with jagt, unlike {@link
   * #runDetached}. The caller closes it.
   */
  Process start(@Nullable Path workingDir, List<String> command);

  /**
   * Starts a command that OUTLIVES jagt and does not share its signals. The returned handle is the
   * command itself, so {@code destroy()} still reaches it.
   */
  Process runDetached(@Nullable Path workingDir, List<String> command);

  /** The process of that id; gone where none runs. */
  Reading<Running> process(long pid);

  /** A process the machine runs. */
  record Running(long pid) {}

  record Result(int exitCode, String stdout, String stderr) {

    /** Itself, or an exception naming {@code action} and what the command actually said. */
    public Result expectSuccess(String action) {
      if (exitCode != 0) {
        throw new CommandFailed(
            action + " failed (exit " + exitCode + "): " + (stderr.isBlank() ? stdout : stderr));
      }
      return this;
    }
  }

  /** The command could not start, timed out, or exited non-zero. */
  final class CommandFailed extends PortFailure {

    private static final long serialVersionUID = 1L;

    public CommandFailed(String message) {
      super(message);
    }

    public CommandFailed(String message, Throwable cause) {
      super(message, cause);
    }
  }

  /**
   * The command was killed because jagt is stopping: no verdict on what it ran, so never a failure
   * to relay.
   */
  final class Stopped extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public Stopped(List<String> command) {
      super("Stopped with jagt: " + String.join(" ", command));
    }
  }
}
