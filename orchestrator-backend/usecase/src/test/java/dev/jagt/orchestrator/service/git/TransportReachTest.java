package dev.jagt.orchestrator.service.git;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class TransportReachTest {

  private static final String CANNOT_READ =
      "remote: Internal API unreachable\nfatal: Could not read from remote repository.";

  private final Path repo = Path.of("/repo");
  private final Processes processes = mock(Processes.class);
  private final ReachLedger ledger = new ReachLedger();
  private final TransportReach transport = new TransportReach(ledger, processes);

  @ParameterizedTest
  @ValueSource(strings = {"fetch", "push", "ls-remote"})
  void losesTheHostsReachWhenNetworkCommandCannotReadFromTheRemote(String subcommand) {
    when(processes.run(
            eq(repo), any(Duration.class), eq(List.of("git", "remote", "get-url", "origin"))))
        .thenReturn(new Processes.Result(0, "https://git.example.test/team/app.git\n", ""));

    transport.observe(
        repo, List.of("git", subcommand, "origin"), new Processes.Result(128, "", CANNOT_READ));

    assertThat(ledger.standing())
        .extracting(ReachLost::driver, ReachLost::host)
        .containsExactly(tuple("git", "git.example.test"));
  }

  @Test
  void losesNothingWhenTheRemoteRefIsMissing() {
    transport.observe(
        repo,
        List.of("git", "fetch", "origin"),
        new Processes.Result(128, "", "fatal: couldn't find remote ref refs/heads/gone"));

    assertThat(ledger.standing()).isEmpty();
  }

  @Test
  void losesNothingWhenTheRemoteIsNoGitRepository() {
    transport.observe(
        repo,
        List.of("git", "fetch", "origin"),
        new Processes.Result(
            128,
            "",
            "fatal: 'team/app.git' does not appear to be a git repository\n" + CANNOT_READ));

    assertThat(ledger.standing()).isEmpty();
  }

  @Test
  void losesNothingWhenTheFailingCommandIsNoNetworkOne() {
    transport.observe(
        repo, List.of("git", "rev-parse", "origin"), new Processes.Result(128, "", CANNOT_READ));

    assertThat(ledger.standing()).isEmpty();
  }

  @Test
  void losesNothingWhenTheRemoteIsFolderOnThisMachine() {
    when(processes.run(
            eq(repo), any(Duration.class), eq(List.of("git", "remote", "get-url", "origin"))))
        .thenReturn(new Processes.Result(0, "/srv/repos/app.git\n", ""));

    transport.observe(
        repo, List.of("git", "fetch", "origin"), new Processes.Result(128, "", CANNOT_READ));

    assertThat(ledger.standing()).isEmpty();
  }

  @Test
  void readsTheRemoteAfterOptionsGitTakes() {
    when(processes.run(
            eq(repo), any(Duration.class), eq(List.of("git", "remote", "get-url", "upstream"))))
        .thenReturn(new Processes.Result(0, "git@git.example.test:team/app.git\n", ""));

    transport.observe(
        repo,
        List.of("git", "-c", "maintenance.auto=false", "fetch", "--prune", "upstream"),
        new Processes.Result(128, "", CANNOT_READ));

    assertThat(ledger.standing()).extracting(ReachLost::host).containsExactly("git.example.test");
  }

  @Test
  void namesTheCommandAndWhatItSaidWhenLosingTheReach() {
    when(processes.run(
            eq(repo), any(Duration.class), eq(List.of("git", "remote", "get-url", "origin"))))
        .thenReturn(new Processes.Result(0, "https://git.example.test/team/app.git\n", ""));

    transport.observe(
        repo, List.of("git", "fetch", "origin"), new Processes.Result(128, "", CANNOT_READ));

    assertThat(ledger.standing().getFirst().said())
        .contains("git fetch origin failed")
        .contains("Internal API unreachable");
  }

  @Test
  void readsNoRemoteWhenNetworkCommandSucceedsAndNoGitLossStands() {
    ledger.lost(new ReachLost("glab", "git.example.test", List.of(), "token rejected"));

    transport.observe(repo, List.of("git", "fetch", "origin"), new Processes.Result(0, "", ""));

    verifyNoInteractions(processes);
  }

  @Test
  void ignoresCommandOfOptionsOnly() {
    transport.observe(repo, List.of("git", "--version"), new Processes.Result(0, "", ""));

    verifyNoInteractions(processes);
  }

  @ParameterizedTest
  @CsvSource({"git.example.test,0", "other.example.test,1"})
  void endsOnlyTheLossOfTheHostWhereNetworkCommandSucceeds(String lostHost, int remaining) {
    ledger.lost(new ReachLost("git", lostHost, List.of(), "could not read"));
    when(processes.run(
            eq(repo), any(Duration.class), eq(List.of("git", "remote", "get-url", "origin"))))
        .thenReturn(new Processes.Result(0, "https://git.example.test/team/app.git\n", ""));

    transport.observe(repo, List.of("git", "fetch", "origin"), new Processes.Result(0, "", ""));

    assertThat(ledger.standing()).hasSize(remaining);
  }
}
