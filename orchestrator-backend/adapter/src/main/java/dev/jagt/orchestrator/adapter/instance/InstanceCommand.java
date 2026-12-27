package dev.jagt.orchestrator.adapter.instance;

import dev.jagt.orchestrator.adapter.process.ChildProcesses;
import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.port.host.layout.Instance;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;

/**
 * {@code instance start <name>} prints the port of a new isolated copy; {@code instance stop
 * <name>} ends it and removes everything of it. {@code --in <folder>} puts the copies somewhere
 * other than {@code ~/.jagt/instances}, for both commands alike.
 */
@Slf4j
public final class InstanceCommand {

  private static final String START = "start";
  private static final String USAGE =
      "usage: instance start|stop <name> [--in <folder>]  (name: a-z, 0-9, '-'; never 'live')";

  private final HostMachine host;
  private final Clock clock;
  private final PrintStream out;
  private final PrintStream err;

  public InstanceCommand(HostMachine host, Clock clock, PrintStream out, PrintStream err) {
    this.host = host;
    this.clock = clock;
    this.out = out;
    this.err = err;
  }

  /** The exit code: 0 done, 1 refused or failed, 2 misused. */
  public int run(List<String> args) {
    if (args.size() < 2 || !List.of(START, "stop").contains(args.get(0))) {
      err.println(USAGE);
      return 2;
    }
    try {
      Instance copy = Instance.of(args.get(1));
      if (copy.isLive()) {
        err.println("refused: 'live' is the human's own instance");
        return 1;
      }
      CopyFolder folder = new CopyFolder(parent(args).resolve(copy.name()));
      if (START.equals(args.get(0))) {
        start(copy, folder);
      } else {
        stop(copy, folder);
      }
      return 0;
    } catch (IllegalArgumentException | IOException refused) {
      log.atWarn()
          .setMessage("instance command refused")
          .addKeyValue("cause", refused.toString())
          .log();
      err.println("refused: " + refused.getMessage());
      return 1;
    } catch (InterruptedException interrupted) {
      Thread.currentThread().interrupt();
      log.atWarn()
          .setMessage("instance command interrupted")
          .addKeyValue("cause", interrupted.toString())
          .log();
      err.println("interrupted");
      return 1;
    }
  }

  private Path parent(List<String> args) {
    int at = args.indexOf("--in");
    Optional<String> named =
        at > 1 && at + 1 < args.size() ? Optional.of(args.get(at + 1)) : Optional.empty();
    return named
        .map(Path::of)
        .orElseGet(() -> host.home().resolve(".jagt").resolve("instances"))
        .toAbsolutePath()
        .normalize();
  }

  private void start(Instance copy, CopyFolder folder) throws IOException, InterruptedException {
    if (folder.exists()) {
      throw new IOException(folder.dir() + " exists: stop '" + copy.name() + "' first");
    }
    Path jar =
        host.jar()
            .orElseThrow(() ->
                new IOException("run from the staged jar: java -jar build/libs/jagt-run.jar"));
    CopyStart starter = new CopyStart(new ChildProcesses(), jar, new CopyStop(), clock);
    out.println(starter.start(copy, folder));
  }

  private void stop(Instance copy, CopyFolder folder) throws IOException {
    new CopyStop().stop(copy, folder);
  }
}
