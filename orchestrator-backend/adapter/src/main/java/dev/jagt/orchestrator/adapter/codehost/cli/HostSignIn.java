package dev.jagt.orchestrator.adapter.codehost.cli;

import dev.jagt.orchestrator.adapter.host.Executables;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.reach.CredentialRejection;
import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.service.OneLine;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import lombok.extern.slf4j.Slf4j;

/** Whether a host's CLI is signed in, and what a refused call of it says about its reach. */
@Slf4j
final class HostSignIn {

  private static final Duration TIMEOUT = Duration.ofSeconds(30);
  private static final Set<String> UNREACHABLE =
      Set.of(
          "no such host",
          "could not resolve",
          "connection refused",
          "network is unreachable",
          "dial tcp");

  private final Processes processes;
  private final Reach reach;
  private final String cli;
  private final Function<String, List<String>> login;
  private final TokenVariables tokens;

  HostSignIn(
      Processes processes,
      Reach reach,
      String cli,
      Function<String, List<String>> login,
      TokenVariables tokens) {
    this.processes = processes;
    this.reach = reach;
    this.cli = cli;
    this.login = login;
    this.tokens = tokens;
  }

  /**
   * A success ends the lost reach of this CLI on {@code hostname}; a failure leaves it standing.
   */
  Answer<String> authenticated(String hostname) {
    try {
      if (signedIn(hostname)) {
        reach.reached(cli, hostname);
        return new Answer<>(Optional.of(cli + " signed in to " + hostname), TokenUsage.NONE);
      }
      return Answer.failed(TokenUsage.NONE, cli + " is not signed in to " + hostname);
    } catch (IllegalStateException e) {
      log.atWarn()
          .setMessage("sign-in read did not run")
          .addKeyValue("cli", cli)
          .addKeyValue("host", hostname)
          .addKeyValue("cause", e.toString())
          .log();
      return Answer.failed(TokenUsage.NONE, cli + " did not run");
    }
  }

  // A host hides a private project from a CLI signed out of it behind the same 404 as one that does
  // not exist.
  boolean signedIn(String hostname) {
    return processes
            .run(
                null,
                TIMEOUT,
                List.of(Executables.resolve(cli), "auth", "status", "--hostname", hostname))
            .exitCode()
        == 0;
  }

  <T> Answer<T> signedOut(String hostname) {
    return signedOut(hostname, "");
  }

  private <T> Answer<T> signedOut(String hostname, String variable) {
    return unreached(
        hostname, login.apply(hostname), cli + " not logged in to " + hostname, variable);
  }

  <T> Answer<T> unreached(String hostname, List<String> fix, String said) {
    return unreached(hostname, fix, said, "");
  }

  private <T> Answer<T> unreached(String hostname, List<String> fix, String said, String variable) {
    ReachLost lost = new ReachLost(cli, hostname, fix, said).withVariable(variable);
    reach.lost(lost);
    return Answer.unreached(lost);
  }

  Answer<String> refusal(String hostname, Processes.Result result) {
    String said = OneLine.clipped(result.stderr().isBlank() ? result.stdout() : result.stderr());
    String lower = said == null ? "" : said.toLowerCase(Locale.ROOT);
    if (CredentialRejection.in(lower)) {
      return signedOut(hostname, tokens.set());
    }
    if (UNREACHABLE.stream().anyMatch(lower::contains)) {
      return unreached(hostname, List.of(), cli + " cannot reach " + hostname + ": " + said);
    }
    reach.reached(cli, hostname);
    return Answer.failed(
        TokenUsage.NONE,
        cli + " exited " + result.exitCode() + (lower.isEmpty() ? "" : ": " + said));
  }
}
