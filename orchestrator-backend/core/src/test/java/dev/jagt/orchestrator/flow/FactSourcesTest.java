package dev.jagt.orchestrator.flow;

import static dev.jagt.orchestrator.flow.TestFactSourcesBuilder.factSources;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class FactSourcesTest {

  @Test
  void agentLiveIsWhatTheWindowSaysWhenItWasRead() {
    FactSources live = factSources().build();
    FactSources gone = factSources().withAgents(_ -> new Reading.Read<>(false)).build();

    assertThat(live.agentLive("ABC-42")).isTrue();
    assertThat(gone.agentLive("ABC-42")).isFalse();
  }

  @Test
  void agentLiveRefusesWhenTheWindowWasNotRead() {
    FactSources unread =
        factSources().withAgents(_ -> new Reading.Unreadable<>(Observation.Cause.FAILED)).build();

    assertThatThrownBy(() -> unread.agentLive("ABC-42")).isInstanceOf(Refusal.class);
  }

  @Test
  void distrustHoldsTheReasonGitGaveAndNothingWhereGitIsTrusted() {
    FactSources distrusted = factSources().withTrust(_ -> new Reading.Read<>("a new hook")).build();
    FactSources trusted = factSources().build();

    assertThat(distrusted.distrust("ABC-42").get()).contains("a new hook");
    assertThat(trusted.distrust("ABC-42").get()).isEmpty();
  }

  @Test
  void distrustRefusesNamingTheTaskAndTheCauseWhenGitWasNotRead() {
    FactSources unread =
        factSources().withTrust(_ -> new Reading.Unreadable<>(Observation.Cause.FAILED)).build();

    assertThatThrownBy(() -> unread.distrust("ABC-42").get())
        .isInstanceOf(Refusal.class)
        .hasMessage("git state of ABC-42 could not be read: unreadable, failed");
  }

  @Test
  void distrustReadsGitOnceHoweverOftenItIsAsked() {
    AtomicInteger reads = new AtomicInteger();
    FactSources counted =
        factSources()
            .withTrust(_ -> {
              reads.incrementAndGet();
              return new Reading.Gone<>();
            })
            .build();
    var once = counted.distrust("ABC-42");

    assertThat(once.get()).isEqualTo(once.get());
    assertThat(reads).hasValue(1);
  }
}
