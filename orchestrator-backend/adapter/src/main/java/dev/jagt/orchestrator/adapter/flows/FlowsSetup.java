package dev.jagt.orchestrator.adapter.flows;

import dev.jagt.orchestrator.adapter.host.Executables;
import dev.jagt.orchestrator.config.role.RoleOptions.Flows;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.host.layout.MarkerPaths;
import dev.jagt.orchestrator.service.OneLine;
import dev.jagt.orchestrator.service.release.Sha256;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * The flows' setup runs when the hash of their lock files differs from the mark, or with no lock.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class FlowsSetup {

  private final Processes processes;
  private final MarkerPaths markers;

  /** The reason the flows must not run, empty when the setup is not owed or finished. */
  public Optional<String> ensure(String role, Flows flows) {
    if (flows.setup().isEmpty() || flows.path().isEmpty()) {
      return Optional.empty();
    }
    Path directory = Path.of(flows.path());
    Path mark = markers.flowsSetup(role);
    String locked;
    try {
      locked = fingerprint(directory, flows.lock());
    } catch (IOException e) {
      return failed("a flows lock file cannot be read", e.toString());
    }
    if (!flows.lock().isEmpty() && locked.equals(stored(mark))) {
      return Optional.empty();
    }
    Optional<String> failure = run(directory, flows);
    if (failure.isEmpty() && !flows.lock().isEmpty()) {
      remember(mark, locked);
    }
    return failure;
  }

  private Optional<String> run(Path directory, Flows flows) {
    List<String> argv = new ArrayList<>(flows.setup());
    argv.set(0, Executables.resolve(argv.get(0)));
    try {
      Processes.Result ran = processes.run(directory, flows.timeout(), argv);
      return ran.exitCode() == 0
          ? Optional.empty()
          : failed("the flows setup failed (exit " + ran.exitCode() + ")", said(ran));
    } catch (IllegalStateException e) {
      return failed("the flows setup did not finish", e.toString());
    }
  }

  private static String said(Processes.Result ran) {
    String stderr = Objects.toString(OneLine.clipped(ran.stderr()), "");
    return stderr.isBlank() ? "exit " + ran.exitCode() : stderr;
  }

  private static String fingerprint(Path directory, List<String> lock) throws IOException {
    List<String> hashes = new ArrayList<>();
    for (String name : lock) {
      hashes.add(Sha256.of(directory.resolve(name)));
    }
    return String.join("\n", hashes);
  }

  private static String stored(Path mark) {
    try {
      return Files.readString(mark);
    } catch (IOException e) {
      log.atDebug()
          .setMessage("flows setup mark unread")
          .addKeyValue("file", mark)
          .addKeyValue("cause", e.toString())
          .log();
      return "";
    }
  }

  private static void remember(Path mark, String locked) {
    try {
      Files.createDirectories(mark.getParent());
      Files.writeString(mark, locked);
    } catch (IOException e) {
      log.atWarn()
          .setMessage("flows setup mark unwritten")
          .addKeyValue("file", mark)
          .addKeyValue("cause", e.toString())
          .addKeyValue("effect", "setup runs again")
          .log();
    }
  }

  private static Optional<String> failed(String reason, String cause) {
    log.atWarn()
        .setMessage("flows setup failed")
        .addKeyValue("reason", reason)
        .addKeyValue("cause", cause)
        .addKeyValue("effect", "flows unrun")
        .log();
    return Optional.of(reason);
  }
}
