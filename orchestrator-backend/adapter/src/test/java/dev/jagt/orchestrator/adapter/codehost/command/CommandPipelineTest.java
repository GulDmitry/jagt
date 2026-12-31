package dev.jagt.orchestrator.adapter.codehost.command;

import static dev.jagt.orchestrator.adapter.codehost.TestHostSettingsBuilder.hostSettings;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.adapter.codehost.HostSettings;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CommitPipeline;
import dev.jagt.orchestrator.port.codehost.DeployJob;
import dev.jagt.orchestrator.port.codehost.OpenThreads;
import dev.jagt.orchestrator.port.codehost.RequestDraft;
import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.port.reach.ReachNeed;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.task.deploy.FailedJob;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.stop.RequestLabels;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class CommandPipelineTest {

  private final Processes processes = mock(Processes.class);
  private final ReachLedger reach = new ReachLedger();
  private final CommandPipeline command = new CommandPipeline(processes, reach);
  private final HostSettings host =
      hostSettings()
          .withKey("orchestrator.projects.shop.codeHost")
          .withPipelineCommand(List.of("/bin/ci-state", "{sha}"))
          .withRetryCommand(List.of("/bin/ci-rerun", "{pipeline}"))
          .build();

  @Nested
  class PipelineStateRead {
    @Test
    void theStatePrintedForTheCommitIsTheCommitsPipeline() {
      when(processes.run(any(Path.class), any(Duration.class), anyList()))
          .thenReturn(new Processes.Result(0, "running\n", ""));

      Answer<CommitPipeline> answer =
          command.pipelines().onCommit(host, "git@anywhere:shop/web.git", "0123abc");

      ArgumentCaptor<List<String>> run = ArgumentCaptor.captor();
      verify(processes).run(any(Path.class), any(Duration.class), run.capture());
      assertThat(run.getValue()).containsExactly("/bin/ci-state", "0123abc");
      assertThat(answer.facts()).contains(new CommitPipeline("running", "0123abc"));
    }

    @Test
    void aCommitWithNoPipelineHasNoPipelineName() {
      when(processes.run(any(Path.class), any(Duration.class), anyList()))
          .thenReturn(new Processes.Result(0, "none\n", ""));

      Answer<CommitPipeline> answer =
          command.pipelines().onCommit(host, "git@anywhere:shop/web.git", "0123abc");

      assertThat(answer.facts()).contains(new CommitPipeline("none", ""));
    }

    @Test
    void branchIsNoFactsAndNoFailureForCommandThatReadsOneCommit() {
      Answer<CommitPipeline> answer =
          command.pipelines().onBranchSince(host, "git@anywhere:shop/web.git", "dev", "0123abc");

      assertThat(answer.facts()).isEmpty();
      assertThat(answer.failure()).isEmpty();
    }

    @Test
    void deployJobIsNoFactsAndNoFailureForCommandThatNamesNoJob() {
      Answer<DeployJob> answer =
          command.pipelines().deployJobOn(host, "git@anywhere:shop/web.git", "0123abc");

      assertThat(answer.facts()).isEmpty();
      assertThat(answer.failure()).isEmpty();
    }

    @Test
    void wordOutsideTheFiveIsAnUnreadPipelineNamingTheKey() {
      when(processes.run(any(Path.class), any(Duration.class), anyList()))
          .thenReturn(new Processes.Result(0, "green", ""));

      Answer<CommitPipeline> answer =
          command.pipelines().onCommit(host, "git@anywhere:shop/web.git", "0123abc");

      assertThat(answer.facts()).isEmpty();
      assertThat(answer.failure())
          .startsWith("orchestrator.projects.shop.pipelineCommand printed 'green'");
    }

    @Test
    void projectWithoutPipelineCommandIsUnreadWithoutRunningAnything() {
      HostSettings bare = hostSettings().withKey("orchestrator.codeHost").build();

      Answer<CommitPipeline> answer =
          command.pipelines().onCommit(bare, "git@anywhere:shop/web.git", "0123abc");

      assertThat(answer.failure())
          .isEqualTo("orchestrator.projects.shop.pipelineCommand is not set");
      verifyNoInteractions(processes);
    }
  }

  @Nested
  class InfrastructureDeath {
    @Test
    void commandExitingSeventyOnFailedPipelineIsReadAsRedOnInfrastructure() {
      when(processes.run(any(Path.class), any(Duration.class), anyList()))
          .thenReturn(new Processes.Result(70, "failed\n", "runner lost"));

      Answer<CommitPipeline> state =
          command.pipelines().onCommit(host, "git@anywhere:shop/web.git", "0123abc");
      Answer<List<FailedJob>> jobs = command.pipelines().failedJobs(host, "0123abc");

      assertThat(state.facts()).contains(new CommitPipeline("failed", "0123abc"));
      assertThat(jobs.facts().get())
          .containsExactly(new FailedJob("0123abc", "0123abc", "infrastructure", true));
    }

    @Test
    void commandExitingZeroOnFailedPipelineIsRedOnTheCode() {
      when(processes.run(any(Path.class), any(Duration.class), anyList()))
          .thenReturn(new Processes.Result(0, "failed\n", ""));

      Answer<List<FailedJob>> jobs = command.pipelines().failedJobs(host, "0123abc");

      assertThat(jobs.facts().get()).isEmpty();
    }

    @Test
    void commandExitingAnyOtherCodeIsFailureOfTheRead() {
      when(processes.run(any(Path.class), any(Duration.class), anyList()))
          .thenReturn(new Processes.Result(2, "", "boom"));

      Answer<List<FailedJob>> jobs = command.pipelines().failedJobs(host, "0123abc");

      assertThat(jobs.facts()).isEmpty();
    }
  }

  @Nested
  class SignInRead {
    private final ReachLost standing =
        new ReachLost("command", "shop", List.of(), "token expired").withProject("shop");

    @Test
    void greenPipelineCommandOnTheHeadCommitEndsTheLostReach() {
      reach.lost(standing);
      when(processes.run(any(Path.class), any(Duration.class), anyList()))
          .thenReturn(
              new Processes.Result(0, "0123abc\n", ""), new Processes.Result(0, "none\n", ""));

      Answer<String> answer = command.signedIn(host, "shop");

      ArgumentCaptor<List<String>> run = ArgumentCaptor.captor();
      verify(processes, times(2)).run(any(Path.class), any(Duration.class), run.capture());
      assertThat(run.getAllValues().getLast()).containsExactly("/bin/ci-state", "0123abc");
      assertThat(answer.facts()).isPresent();
      assertThat(reach.standing()).isEmpty();
    }

    @Test
    void redPipelineCommandKeepsTheLostReach() {
      reach.lost(standing);
      when(processes.run(any(Path.class), any(Duration.class), anyList()))
          .thenReturn(
              new Processes.Result(0, "0123abc\n", ""),
              new Processes.Result(3, "", "token expired"));

      Answer<String> answer = command.signedIn(host, "shop");

      assertThat(answer.facts()).isEmpty();
      assertThat(reach.standing()).hasSize(1);
    }

    @Test
    void projectWithoutPipelineCommandHasNoReadToRun() {
      HostSettings bare = hostSettings().withKey("orchestrator.codeHost").build();

      assertThat(command.signedIn(bare, "shop").facts()).isEmpty();
      verifyNoInteractions(processes);
    }

    @Test
    void unreadHeadCommitIsFailedReadAndRunsNoPipelineCommand() {
      when(processes.run(any(Path.class), any(Duration.class), anyList()))
          .thenReturn(new Processes.Result(128, "", "not a git repository"));

      Answer<String> answer = command.signedIn(host, "shop");

      assertThat(answer.failure()).contains("git HEAD unread");
      verify(processes).run(any(Path.class), any(Duration.class), anyList());
    }
  }

  @Nested
  class CommandFailureLostReach {
    @Test
    void commandExitingNonZeroSaysWhatItSaid() {
      when(processes.run(any(Path.class), any(Duration.class), anyList()))
          .thenReturn(new Processes.Result(3, "", "HTTP 500"));

      Answer<CommitPipeline> answer =
          command.pipelines().onCommit(host, "git@anywhere:shop/web.git", "0123abc");

      assertThat(answer.failure())
          .isEqualTo("orchestrator.projects.shop.pipelineCommand exited 3: HTTP 500");
    }

    @Test
    void commandSayingItsTokenExpiredIsLostReachOfItsProjectAndNoCardFailure() {
      when(processes.run(any(Path.class), any(Duration.class), anyList()))
          .thenReturn(new Processes.Result(3, "", "token expired"));

      Answer<CommitPipeline> answer =
          command.pipelines().onCommit(host, "git@anywhere:shop/web.git", "0123abc");

      assertThat(answer.reach().orElseThrow().scope())
          .isEqualTo(new ReachLost.Scope(ReachNeed.NEEDED, "shop", ""));
    }

    @Test
    void commandExitingSeventySevenIsSignedOutAndTheProjectsLoginCommandIsTheFix() {
      HostSettings withLogin =
          hostSettings()
              .withKey("orchestrator.codeHost")
              .withPipelineCommand(List.of("/bin/ci-state", "{sha}"))
              .withLoginCommand(List.of("ci-login", "--web"))
              .build();
      when(processes.run(any(Path.class), any(Duration.class), anyList()))
          .thenReturn(new Processes.Result(77, "", ""));

      Answer<CommitPipeline> answer =
          command.pipelines().onCommit(withLogin, "git@anywhere:shop/web.git", "0123abc");

      assertThat(answer.reach().orElseThrow().fix()).containsExactly("ci-login", "--web");
    }

    @Test
    void commandExitingSeventySevenIsHeldAsLostReachUntilReadSucceeds() {
      when(processes.run(any(Path.class), any(Duration.class), anyList()))
          .thenReturn(new Processes.Result(77, "", ""));

      command.pipelines().onCommit(host, "git@anywhere:shop/web.git", "0123abc");

      assertThat(reach.standing()).extracting(ReachLost::driver).containsExactly("command");
    }

    @Test
    void commandNotInstalledIsLostReachWithNoCommandToFixIt() {
      HostSettings uninstalled =
          hostSettings()
              .withKey("orchestrator.codeHost")
              .withPipelineCommand(List.of("no-such-ci-program", "{sha}"))
              .build();
      when(processes.run(any(Path.class), any(Duration.class), anyList()))
          .thenThrow(new IllegalStateException("Failed to start command"));

      Answer<CommitPipeline> answer =
          command.pipelines().onCommit(uninstalled, "git@anywhere:shop/web.git", "0123abc");

      assertThat(answer.reach().orElseThrow().fix()).isEmpty();
    }

    @Test
    void theNextCommandThatPrintsStateEndsTheLostReach() {
      when(processes.run(any(Path.class), any(Duration.class), anyList()))
          .thenReturn(new Processes.Result(77, "", ""))
          .thenReturn(new Processes.Result(0, "success\n", ""));
      command.pipelines().onCommit(host, "git@anywhere:shop/web.git", "0123abc");

      command.pipelines().onCommit(host, "git@anywhere:shop/web.git", "0123abc");

      assertThat(reach.standing()).isEmpty();
    }
  }

  @Nested
  class RetryAndClose {
    @Test
    void theRetryCommandGetsThePipelineAddress() {
      when(processes.run(any(Path.class), any(Duration.class), anyList()))
          .thenReturn(new Processes.Result(0, "ok", ""));

      Answer<String> answer =
          command.pipelines().retryFailed(host, "https://ci.example.invalid/runs/9");

      ArgumentCaptor<List<String>> run = ArgumentCaptor.captor();
      verify(processes).run(any(Path.class), any(Duration.class), run.capture());
      assertThat(run.getValue())
          .containsExactly("/bin/ci-rerun", "https://ci.example.invalid/runs/9");
      assertThat(answer.facts()).isPresent();
    }

    @Test
    void withoutRetryCommandNothingIsReRun() {
      HostSettings noRetry =
          hostSettings()
              .withKey("orchestrator.codeHost")
              .withPipelineCommand(List.of("/bin/ci-state", "{sha}"))
              .build();

      Answer<String> answer =
          command.pipelines().retryFailed(noRetry, "https://ci.example.invalid/runs/9");

      assertThat(answer.failure()).isEqualTo("orchestrator.projects.shop.retryCommand is not set");
    }

    @Test
    void theCloseCommandGetsTheRequestAddress() {
      HostSettings closing =
          hostSettings()
              .withKey("orchestrator.codeHost")
              .withPipelineCommand(List.of("/bin/ci-state", "{sha}"))
              .withWrites(
                  new ProjectConfig.Writes(
                      List.of("/bin/ci-close", "{request}"), RequestLabels.NONE))
              .build();
      when(processes.run(any(Path.class), any(Duration.class), anyList()))
          .thenReturn(new Processes.Result(0, "ok", ""));

      Answer<String> answer =
          command.requests().closeRequest(closing, "https://ci.example.invalid/requests/9");

      ArgumentCaptor<List<String>> run = ArgumentCaptor.captor();
      verify(processes).run(any(Path.class), any(Duration.class), run.capture());
      assertThat(run.getValue())
          .containsExactly("/bin/ci-close", "https://ci.example.invalid/requests/9");
      assertThat(answer.facts()).isPresent();
    }

    @Test
    void withoutCloseCommandNoRequestIsClosed() {
      Answer<String> answer =
          command.requests().closeRequest(host, "https://ci.example.invalid/requests/9");

      assertThat(answer.failure()).isEqualTo("orchestrator.projects.shop.closeCommand is not set");
      verifyNoInteractions(processes);
    }
  }

  @Nested
  class StartupCommandChecks {
    @Test
    void startupRefusesCommandWhoseProgramIsNowhereNamingTheKey() {
      HostSettings missing =
          hostSettings()
              .withKey("orchestrator.codeHost")
              .withPipelineCommand(List.of("no-such-ci-program", "{sha}"))
              .build();

      assertThat(command.problems(missing))
          .extracting(Problem::key)
          .containsExactly("orchestrator.projects.shop.pipelineCommand");
    }

    @Test
    void startupRefusesCommandHostWithoutPipelineCommand() {
      HostSettings bare = hostSettings().withKey("orchestrator.codeHost").build();

      assertThat(command.problems(bare))
          .extracting(Problem::key)
          .containsExactly("orchestrator.projects.shop.pipelineCommand");
    }
  }

  @Nested
  class NotesAndRequests {
    @Test
    void commandHostReadsNoNotesAndRunsNothing() {
      Answer<OpenThreads> answer =
          command.requests().openThreads(host, "https://ci.example.invalid/requests/9");

      assertThat(answer.facts()).contains(OpenThreads.NONE);
      verifyNoInteractions(processes);
    }

    @Test
    void commandHostReportsNoNoteResolvedAndRunsNothing() {
      Answer<List<String>> answer =
          command.requests().resolvedNotes(host, "https://ci.example.invalid/requests/9");

      assertThat(answer.facts()).contains(List.of());
      verifyNoInteractions(processes);
    }

    @Test
    void theNotesCommandPrintsTheRequestsNoteIdsOnePerLine() {
      HostSettings noting =
          hostSettings()
              .withPipelineCommand(List.of("/bin/ci-state", "{sha}"))
              .withNotesCommand(List.of("/bin/ci-notes", "{request}"))
              .build();
      when(processes.run(any(Path.class), any(Duration.class), anyList()))
          .thenReturn(new Processes.Result(0, "n-7\n\n n-9 \n", ""));

      Answer<OpenThreads> answer =
          command.requests().openThreads(noting, "https://ci.example.invalid/requests/9");

      ArgumentCaptor<List<String>> run = ArgumentCaptor.captor();
      verify(processes).run(any(Path.class), any(Duration.class), run.capture());
      assertThat(run.getValue())
          .containsExactly("/bin/ci-notes", "https://ci.example.invalid/requests/9");
      assertThat(answer.facts())
          .contains(OpenThreads.of(List.of("n-7", "n-9"), List.of("n-7", "n-9"), ""));
    }

    @Test
    void failingNotesCommandLeavesTheNoteIdsUnknownNamingTheKey() {
      HostSettings noting =
          hostSettings()
              .withPipelineCommand(List.of("/bin/ci-state", "{sha}"))
              .withNotesCommand(List.of("/bin/ci-notes", "{request}"))
              .build();
      when(processes.run(any(Path.class), any(Duration.class), anyList()))
          .thenReturn(new Processes.Result(2, "", "rate limited"));

      Answer<OpenThreads> answer =
          command.requests().openThreads(noting, "https://ci.example.invalid/requests/9");

      assertThat(answer.facts()).isEmpty();
      assertThat(answer.failure())
          .isEqualTo("orchestrator.projects.shop.notesCommand exited 2: rate limited");
    }

    @Test
    void noRequestIsOpenedAndNothingFailed() {
      Answer<String> answer =
          command
              .requests()
              .openRequest(
                  host,
                  "git@git.example.invalid:shop/web.git",
                  new RequestDraft("b", "main", "t", "d"));

      assertThat(answer.facts()).isEmpty();
      assertThat(answer.failure()).isEmpty();
    }

    @Test
    void noOpenRequestCanBeReadAndNothingFailed() {
      Answer<String> answer =
          command.requests().openRequestOf(host, "git@git.example.invalid:shop/web.git", "b");

      assertThat(answer.facts()).isEmpty();
      assertThat(answer.failure()).isEmpty();
    }
  }
}
