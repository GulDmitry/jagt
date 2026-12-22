package dev.jagt.orchestrator.service.git;

import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.service.OneLine;
import dev.jagt.orchestrator.task.repo.GitRemote;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Reads what a network git command says about the reach of its remote's host: a failure of the
 * transport loses it, a success ends the loss; a failure of the repository itself says nothing.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TransportReach {

  static final String DRIVER = "git";

  private static final Duration TIMEOUT = Duration.ofSeconds(30);
  private static final Set<String> NETWORK = Set.of("fetch", "push", "ls-remote");
  private static final Set<String> VALUED_OPTIONS = Set.of("-c", "-C");
  private static final List<String> TRANSPORT =
      List.of(
          "could not read from remote repository",
          "could not resolve host",
          "failed to connect",
          "connection refused",
          "connection timed out",
          "network is unreachable");
  private static final String NOT_A_REPOSITORY = "does not appear to be a git repository";

  private final Reach reach;
  private final Processes processes;

  void observe(Path workingDir, List<String> command, Processes.Result result) {
    remoteNamed(command)
        .ifPresent(remote -> {
          if (result.exitCode() == 0) {
            reached(workingDir, remote);
          } else if (transportFailed(result)) {
            lost(workingDir, remote, command, result);
          }
        });
  }

  private void reached(Path workingDir, String remote) {
    if (reach.standing().stream().anyMatch(lost -> DRIVER.equals(lost.driver()))) {
      hostOf(workingDir, remote).ifPresent(host -> reach.reached(DRIVER, host));
    }
  }

  private void lost(Path workingDir, String remote, List<String> command, Processes.Result result) {
    String said = OneLine.clipped(result.stderr().isBlank() ? result.stdout() : result.stderr());
    hostOf(workingDir, remote)
        .ifPresent(host ->
            reach.lost(
                new ReachLost(
                    DRIVER,
                    host,
                    List.of(),
                    "git " + subcommandOf(command) + " " + remote + " failed: " + said)));
  }

  private static boolean transportFailed(Processes.Result result) {
    String said = (result.stderr() + "\n" + result.stdout()).toLowerCase(Locale.ROOT);
    return !said.contains(NOT_A_REPOSITORY) && TRANSPORT.stream().anyMatch(said::contains);
  }

  private static Optional<String> remoteNamed(List<String> command) {
    int at = subcommandAt(command);
    if (at < 0 || !NETWORK.contains(command.get(at))) {
      return Optional.empty();
    }
    return command.stream().skip(at + 1L).filter(argument -> !argument.startsWith("-")).findFirst();
  }

  private static String subcommandOf(List<String> command) {
    return command.get(subcommandAt(command));
  }

  private static int subcommandAt(List<String> command) {
    int at = 1;
    while (at < command.size() && command.get(at).startsWith("-")) {
      at += VALUED_OPTIONS.contains(command.get(at)) ? 2 : 1;
    }
    return "git".equals(command.getFirst()) && at < command.size() ? at : -1;
  }

  private Optional<String> hostOf(Path workingDir, String remote) {
    try {
      Processes.Result url =
          processes.run(workingDir, TIMEOUT, List.of("git", "remote", "get-url", remote));
      String address = url.exitCode() == 0 ? url.stdout().strip() : remote;
      return Optional.ofNullable(GitRemote.host(address))
          .map(host -> host.toLowerCase(Locale.ROOT));
    } catch (IllegalStateException e) {
      log.atWarn()
          .setMessage("remote address not read")
          .addKeyValue("remote", remote)
          .addKeyValue("cause", e.toString())
          .log();
      return Optional.empty();
    }
  }
}
