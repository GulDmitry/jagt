package dev.jagt.orchestrator.adapter.herdr;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.jagt.orchestrator.adapter.FakeProcesses;
import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.port.host.Processes;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class HerdrCheckTest {

  @Test
  void namesTheKeyAndTheMissingBinaryWhereHerdrIsChosenAndNotInstalled() {
    List<Problem> problems =
        new HerdrCheck(new HerdrProperties("no-such-herdr", ""), new FakeProcesses()).problems();

    assertThat(problems)
        .singleElement()
        .satisfies(problem -> {
          assertThat(problem.key()).isEqualTo("orchestrator.herdr.command");
          assertThat(problem.text()).contains("orchestrator.multiplexer", "no-such-herdr");
        });
  }

  @Test
  void acceptsTheProtocolJagtWasBuiltAgainst() {
    FakeProcesses processes =
        new FakeProcesses().answering(new Processes.Result(0, "{\"protocol\": 22}", ""));

    assertThat(new HerdrCheck(new HerdrProperties("sh", ""), processes).problems()).isEmpty();
  }

  @Test
  void namesFoundAndExpectedProtocolWhereHerdrSpeaksAnother() {
    FakeProcesses processes =
        new FakeProcesses().answering(new Processes.Result(0, "{\"protocol\": 23}", ""));

    assertThat(new HerdrCheck(new HerdrProperties("sh", ""), processes).problems())
        .singleElement()
        .satisfies(problem -> {
          assertThat(problem.key()).isEqualTo("orchestrator.herdr.command");
          assertThat(problem.text()).contains("protocol 23", "protocol 22", "tmux");
        });
  }

  @Test
  void refusesAnAnswerThatIsNotJson() {
    FakeProcesses processes =
        new FakeProcesses().answering(new Processes.Result(0, "not json", ""));

    assertThat(new HerdrCheck(new HerdrProperties("sh", ""), processes).problems())
        .singleElement()
        .satisfies(problem -> assertThat(problem.text()).contains("unknown", "protocol 22"));
  }

  @Test
  void refusesAnAnswerWithoutProtocol() {
    FakeProcesses processes = new FakeProcesses().answering(new Processes.Result(0, "{}", ""));

    assertThat(new HerdrCheck(new HerdrProperties("sh", ""), processes).problems())
        .singleElement()
        .satisfies(problem -> assertThat(problem.text()).contains("unknown", "protocol 22"));
  }

  @Test
  void refusesWhereTheSchemaCommandExitsNonZero() {
    FakeProcesses processes =
        new FakeProcesses().answering(new Processes.Result(2, "", "no such command"));

    assertThat(new HerdrCheck(new HerdrProperties("sh", ""), processes).problems())
        .singleElement()
        .satisfies(problem -> assertThat(problem.text()).contains("unknown", "protocol 22"));
  }

  @Test
  void refusesWhereTheSchemaCommandCannotRun() {
    FakeProcesses processes = new FakeProcesses().failing(new IllegalStateException("boom"));

    assertThat(new HerdrCheck(new HerdrProperties("sh", ""), processes).problems())
        .singleElement()
        .satisfies(problem -> assertThat(problem.text()).contains("unknown", "protocol 22"));
  }

  @Test
  void stripsTheConfiguredHome() {
    assertThat(new HerdrProperties("herdr", " /state/herdr ").home()).isEqualTo("/state/herdr");
  }

  @ParameterizedTest
  @ValueSource(strings = {"/", "..", "/a/../herdr", "/state/other", "state/herdr", "~"})
  void refusesHomeHerdrCannotAddress(String home) {
    assertThatThrownBy(() -> new HerdrProperties("herdr", home))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void keepsHerdrAsTheBinaryWhereNoneIsConfigured() {
    assertThat(new HerdrProperties("  ", "").command()).isEqualTo("herdr");
  }
}
