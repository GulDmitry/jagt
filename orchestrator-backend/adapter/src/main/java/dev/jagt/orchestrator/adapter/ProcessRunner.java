package dev.jagt.orchestrator.adapter;

import dev.jagt.orchestrator.adapter.host.RunningProcesses;
import dev.jagt.orchestrator.adapter.host.StartEnvironment;
import dev.jagt.orchestrator.adapter.process.ChildProcesses;
import dev.jagt.orchestrator.adapter.process.CommandExecutions;
import dev.jagt.orchestrator.adapter.process.DetachedLaunch;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.task.observe.Reading;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.context.SmartLifecycle;
import org.springframework.context.annotation.Bean;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class ProcessRunner implements Processes, AutoCloseable {

  private final ChildProcesses children;
  private final AtomicBoolean closing = new AtomicBoolean();
  private final CommandExecutions executions;

  public ProcessRunner(ChildProcesses children) {
    this.children = children;
    this.executions = new CommandExecutions(children, closing);
  }

  @Bean
  static ChildProcesses children() {
    return new ChildProcesses();
  }

  @Bean
  public Lifecycle lifecycle() {
    return new Lifecycle(children, closing);
  }

  @Override
  public Result run(@Nullable Path workingDir, Duration timeout, List<String> command) {
    return run(workingDir, timeout, Map.of(), command);
  }

  @Override
  public Result run(
      @Nullable Path workingDir, Duration timeout, Map<String, String> env, List<String> command) {
    return executions.execute(workingDir, timeout, env, null, Integer.MAX_VALUE, command);
  }

  @Override
  public Result run(
      @Nullable Path workingDir,
      Duration timeout,
      Map<String, String> env,
      String stdin,
      List<String> command) {
    return executions.execute(workingDir, timeout, env, stdin, Integer.MAX_VALUE, command);
  }

  @Override
  public Result runBounded(
      @Nullable Path workingDir, Duration timeout, int maxStdoutChars, List<String> command) {
    return executions.execute(workingDir, timeout, Map.of(), null, maxStdoutChars, command);
  }

  @Override
  public Process start(@Nullable Path workingDir, List<String> command) {
    try {
      ProcessBuilder builder =
          StartEnvironment.defaults().withWorkingDir(workingDir).builder(command);
      builder.redirectError(ProcessBuilder.Redirect.DISCARD);
      return children.spawn(builder);
    } catch (IOException e) {
      throw new Processes.CommandFailed("Failed to start command: " + String.join(" ", command), e);
    }
  }

  @Override
  public Reading<Running> process(long pid) {
    return RunningProcesses.find(pid);
  }

  /**
   * A GUI launcher's CLI blocks until its window closes, so waiting would time out and destroy that
   * window.
   */
  @Override
  public Process runDetached(@Nullable Path workingDir, List<String> command) {
    try {
      List<String> detached = DetachedLaunch.detachedFrom(command);
      DetachedLaunch.requireOnPath(command);
      ProcessBuilder builder =
          StartEnvironment.defaults().withWorkingDir(workingDir).builder(detached);
      builder.redirectInput(ProcessBuilder.Redirect.from(new java.io.File("/dev/null")));
      builder.redirectOutput(ProcessBuilder.Redirect.DISCARD);
      builder.redirectError(ProcessBuilder.Redirect.DISCARD);
      long startedAt = System.nanoTime();
      Process launched = children.spawnDetached(builder);
      // The wrapper always starts, so a missing binary is not an IOException but the wrapper
      // exiting 127.
      // A launcher handing off to a running instance also exits at once, and that one exits ZERO.
      DetachedLaunch.requireNotExitedFailing(launched, command);
      DetachedLaunch.reportLifeOf(launched, command, !detached.equals(command), startedAt);
      return launched;
    } catch (IOException e) {
      throw new Processes.CommandFailed("Failed to launch: " + String.join(" ", command), e);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new Processes.CommandFailed(
          "Interrupted while launching: " + String.join(" ", command), e);
    }
  }

  /** A detached launch outlives jagt by design, so only a command something waits on is stopped. */
  @Override
  public void close() {
    children.close();
  }

  /** Stops the children with the context and reopens them on a restart. */
  @RequiredArgsConstructor
  public static final class Lifecycle implements SmartLifecycle {

    /** Stops after {@code ShutdownEndings}, whose window kills still run commands through here. */
    static final int PHASE = DEFAULT_PHASE - 4096;

    private final ChildProcesses children;
    private final AtomicBoolean closing;

    /**
     * The signal stopping jagt reaches its process group first: a command ending from here on was
     * not judged.
     */
    @EventListener(ContextClosedEvent.class)
    public void closes() {
      closing.set(true);
    }

    @Override
    public void start() {
      children.reopen();
    }

    @Override
    public boolean isRunning() {
      return !children.isClosed();
    }

    @Override
    public int getPhase() {
      return PHASE;
    }

    @Override
    public void stop() {
      children.close();
    }
  }
}
