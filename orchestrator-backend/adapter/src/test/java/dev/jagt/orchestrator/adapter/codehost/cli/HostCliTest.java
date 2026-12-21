package dev.jagt.orchestrator.adapter.codehost.cli;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.port.reach.ReachNeed;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class HostCliTest {

  private final Processes processes = mock(Processes.class);
  private final ReachLedger reach = new ReachLedger();
  private final HostCli cli =
      new HostCli(
          processes,
          reach,
          "sh",
          host -> List.of("auth", "login", "--hostname", host),
          new TokenVariables(_ -> Optional.empty(), List.of()));

  @Nested
  class LostReachCause {
    @Test
    void startupRefusesSelectedCliMissingFromPathNamingTheKey() {
      HostCli missing =
          new HostCli(
              processes,
              reach,
              "no-such-host-cli",
              _ -> List.of(),
              new TokenVariables(_ -> Optional.empty(), List.of()));

      assertThat(missing.missing("orchestrator.codeHost"))
          .extracting(Problem::key)
          .containsExactly("orchestrator.codeHost");
    }

    @Test
    void cliMissingFromPathIsLostReachWithNoCommandToFixIt() {
      HostCli missing =
          new HostCli(
              processes,
              reach,
              "no-such-host-cli",
              _ -> List.of(),
              new TokenVariables(_ -> Optional.empty(), List.of()));
      when(processes.run(isNull(), any(Duration.class), anyList()))
          .thenThrow(new IllegalStateException("Failed to start"));

      Answer<String> answer = missing.run("git.example.invalid", List.of("api"));

      assertThat(answer.reach())
          .contains(
              new ReachLost(
                  "no-such-host-cli",
                  "git.example.invalid",
                  List.of(),
                  "no-such-host-cli is not installed"));
    }

    @Test
    void cliSignedOutNamesItsOwnLoginAsTheFix() {
      when(processes.run(isNull(), any(Duration.class), anyList()))
          .thenReturn(new Processes.Result(1, "", "HTTP 404"))
          .thenReturn(new Processes.Result(1, "", "not authenticated"));

      Answer<String> answer = cli.run("git.example.invalid", List.of("api"));

      assertThat(answer.reach().orElseThrow().fix())
          .endsWith("auth", "login", "--hostname", "git.example.invalid");
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
          "HTTP 401: Bad credentials",
          "HTTP 403: Forbidden",
          "error: your token has expired",
          "the token has been revoked"
        })
    void hostRefusingTheLoginIsLostReachWithTheClisLoginAsTheFix(String refusal) {
      when(processes.run(isNull(), any(Duration.class), anyList()))
          .thenReturn(new Processes.Result(1, "", refusal));

      Answer<String> answer = cli.run("git.example.invalid", List.of("api"));

      assertThat(answer.reach().orElseThrow().fix()).isNotEmpty();
    }

    @Test
    void hostThatCannotBeReachedIsLostReachWithNoCommandToFixIt() {
      when(processes.run(isNull(), any(Duration.class), anyList()))
          .thenReturn(
              new Processes.Result(1, "", "dial tcp: lookup git.example.invalid: no such host"));

      Answer<String> answer = cli.run("git.example.invalid", List.of("api"));

      assertThat(answer.reach().orElseThrow().fix()).isEmpty();
    }
  }

  @Nested
  class SignInRead {
    private final ReachLost rejected =
        new ReachLost("sh", "git.example.invalid", List.of(), "token rejected");

    @Test
    void signedInCliEndsTheLostReachOfItsHost() {
      reach.lost(rejected);
      when(processes.run(isNull(), any(Duration.class), anyList()))
          .thenReturn(new Processes.Result(0, "ok", ""));

      Answer<String> answer = cli.authenticated("git.example.invalid");

      assertThat(answer.facts()).isPresent();
      assertThat(reach.standing()).isEmpty();
    }

    @Test
    void signedOutCliKeepsTheLostReachOfItsHost() {
      reach.lost(rejected);
      when(processes.run(isNull(), any(Duration.class), anyList()))
          .thenReturn(new Processes.Result(1, "", "The token is invalid"));

      Answer<String> answer = cli.authenticated("git.example.invalid");

      assertThat(answer.facts()).isEmpty();
      assertThat(reach.standing()).containsExactly(rejected);
    }

    @Test
    void cliThatDoesNotRunKeepsTheLostReachOfItsHost() {
      reach.lost(rejected);
      when(processes.run(isNull(), any(Duration.class), anyList()))
          .thenThrow(new IllegalStateException("Failed to start"));

      Answer<String> answer = cli.authenticated("git.example.invalid");

      assertThat(answer.facts()).isEmpty();
      assertThat(reach.standing()).containsExactly(rejected);
    }
  }

  @Nested
  class RejectedCredential {
    @Test
    void rejectedTokenFromEnvironmentNamesItsVariableOnTheLostReach() {
      HostCli withToken =
          new HostCli(
              processes,
              reach,
              "sh",
              _ -> List.of("auth", "login"),
              new TokenVariables(
                  name -> "HOST_TOKEN".equals(name) ? Optional.of("x") : Optional.empty(),
                  List.of("OTHER_TOKEN", "HOST_TOKEN")));
      when(processes.run(isNull(), any(Duration.class), anyList()))
          .thenReturn(new Processes.Result(1, "", "HTTP 401: Bad credentials"));

      Answer<String> answer = withToken.run("git.example.invalid", List.of("api"));

      assertThat(answer.reach().orElseThrow().scope())
          .isEqualTo(new ReachLost.Scope(ReachNeed.NEEDED, "", "HOST_TOKEN"));
    }

    @Test
    void rejectedStoredLoginNamesNoVariable() {
      when(processes.run(isNull(), any(Duration.class), anyList()))
          .thenReturn(new Processes.Result(1, "", "HTTP 401: Bad credentials"));

      Answer<String> answer = cli.run("git.example.invalid", List.of("api"));

      assertThat(answer.reach().orElseThrow().scope())
          .isEqualTo(new ReachLost.Scope(ReachNeed.NEEDED, "", ""));
    }
  }

  @Nested
  class FailedReadNotLost {
    @Test
    void hostRefusingRequestOnItsRateLimitIsFailedReadNotLostReach() {
      when(processes.run(isNull(), any(Duration.class), anyList()))
          .thenReturn(new Processes.Result(1, "", "HTTP 403: API rate limit exceeded"));

      Answer<String> answer = cli.run("git.example.invalid", List.of("api"));

      assertThat(answer.reach()).isEmpty();
      assertThat(reach.standing()).isEmpty();
    }

    @Test
    void hostAnsweringWithServerErrorIsFailedReadNotLostReach() {
      when(processes.run(isNull(), any(Duration.class), anyList()))
          .thenReturn(new Processes.Result(1, "", "HTTP 500"));

      Answer<String> answer = cli.run("git.example.invalid", List.of("api"));

      assertThat(answer.reach()).isEmpty();
      assertThat(reach.standing()).isEmpty();
    }

    @Test
    void cliTimingOutIsFailedReadNotLostReach() {
      when(processes.run(isNull(), any(Duration.class), anyList()))
          .thenThrow(new IllegalStateException("Command timed out after PT30S"));

      Answer<String> answer = cli.run("git.example.invalid", List.of("api"));

      assertThat(answer.reach()).isEmpty();
      assertThat(answer.failure()).startsWith("sh did not run");
    }
  }

  @Nested
  class LostReachEnds {
    @Test
    void theNextReadThatSucceedsEndsTheLostReachOfThatHost() {
      when(processes.run(isNull(), any(Duration.class), anyList()))
          .thenReturn(new Processes.Result(1, "", "HTTP 401"))
          .thenReturn(new Processes.Result(0, "ok", ""));
      cli.run("git.example.invalid", List.of("api"));

      cli.run("git.example.invalid", List.of("api"));

      assertThat(reach.standing()).isEmpty();
    }

    @Test
    void hostAnsweringWithServerErrorEndsTheLostReachOfThatHost() {
      when(processes.run(isNull(), any(Duration.class), anyList()))
          .thenReturn(new Processes.Result(1, "", "HTTP 401"))
          .thenReturn(new Processes.Result(1, "", "HTTP 500"));
      cli.run("git.example.invalid", List.of("api"));

      cli.run("git.example.invalid", List.of("api"));

      assertThat(reach.standing()).isEmpty();
    }

    @Test
    void readSucceedingOnAnotherHostLeavesTheLostReachStanding() {
      when(processes.run(isNull(), any(Duration.class), anyList()))
          .thenReturn(new Processes.Result(1, "", "HTTP 401"))
          .thenReturn(new Processes.Result(0, "ok", ""));
      cli.run("git.example.invalid", List.of("api"));

      cli.run("other.example.invalid", List.of("api"));

      assertThat(reach.standing())
          .extracting(ReachLost::host)
          .containsExactly("git.example.invalid");
    }
  }
}
