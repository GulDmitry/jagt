package dev.jagt.orchestrator.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.port.reach.ReachNeed;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.reach.ReachHold;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CodeHostReachProbeTest {

  private final ReachLedger ledger = new ReachLedger();
  private final ChosenCodeHostSignIn signIn = mock(ChosenCodeHostSignIn.class);
  private final ReachLost rejected =
      new ReachLost("gh", "git.example.test", List.of(), "token rejected");
  private CodeHostReachProbe probe;

  @BeforeEach
  void holdShipWithNoRequest() {
    StateService state = mock(StateService.class);
    when(state.tasks())
        .thenReturn(
            Map.of(
                "ABC-1",
                TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEWED)
                    .repos(
                        List.of(
                            new TaskRepo(
                                "proj", "/wt", "https://git.example.test/team/app.git", null)))
                    .build()));
    probe = new CodeHostReachProbe(ledger, new ReachHold(ledger), state, signIn);
  }

  @Test
  void readsTheHeldHostThroughTheTasksProjectAndEndsTheReachOnSuccess() {
    ledger.lost(rejected);
    when(signIn.signedIn("proj", "git.example.test"))
        .thenAnswer(_ -> {
          ledger.reached("gh", "git.example.test");
          return new Answer<>(Optional.of("signed in"), TokenUsage.NONE);
        });

    probe.readStanding();

    verify(signIn).signedIn("proj", "git.example.test");
    assertThat(ledger.standing()).isEmpty();
  }

  @Test
  void aSignInThatHoldsEndsTheGitTransportLoss() {
    ledger.lost(new ReachLost("git", "git.example.test", List.of(), "could not read"));
    when(signIn.signedIn("proj", "git.example.test"))
        .thenReturn(new Answer<>(Optional.of("signed in"), TokenUsage.NONE));

    probe.readStanding();

    assertThat(ledger.standing()).isEmpty();
  }

  @Test
  void aFailedReadKeepsTheReach() {
    ledger.lost(rejected);
    when(signIn.signedIn("proj", "git.example.test")).thenReturn(Answer.unavailable());

    probe.readStanding();

    assertThat(ledger.standing()).containsExactly(rejected);
  }

  @Test
  void readsNothingWhileNoReachStands() {
    probe.readStanding();

    verify(signIn, never()).signedIn("proj", "git.example.test");
  }

  @Test
  void readsNothingWhileOnlyAnOptionalReachStands() {
    ledger.lost(
        new ReachLost(
            "gh",
            "git.example.test",
            List.of(),
            "token rejected",
            0L,
            new ReachLost.Scope(ReachNeed.OPTIONAL, "", "")));

    probe.readStanding();

    verify(signIn, never()).signedIn("proj", "git.example.test");
  }
}
