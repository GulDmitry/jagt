package dev.jagt.orchestrator.stand;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assumptions.assumeThat;

import dev.jagt.orchestrator.adapter.host.SystemHost;
import dev.jagt.orchestrator.adapter.replay.Recording;
import dev.jagt.orchestrator.stand.StandOutcome.Ending;
import dev.jagt.orchestrator.stand.adversary.AdversarialPlan;
import dev.jagt.orchestrator.stand.adversary.AdversarialSession;
import dev.jagt.orchestrator.stand.adversary.ChatCompletionReader;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("model")
class AdversarialStandTest {

  @Test
  void everyTaskReachesDeployOrNamedStopWhateverTheSessionDoes() throws Exception {
    String endpoint = StandInputs.of("orchestrator.opencode.endpoint", "");
    assumeThat(endpoint).as("-PopencodeEndpoint names the adversary's model").isNotBlank();
    Path honest =
        Path.of(AdversarialStandTest.class.getResource("/recordings/happy-path.jsonl").toURI());
    AdversarialPlan plan =
        new AdversarialSession(
                ChatCompletionReader.named(
                    new SystemHost(),
                    endpoint,
                    StandInputs.of("orchestrator.opencode.model", ""),
                    StandInputs.of("orchestrator.opencode.apiKeyEnv", "")))
            .play(Recording.read(honest));
    Path played = Files.createTempFile("adversarial-", ".jsonl");
    Recording.write(played, plan.lines());
    try (StandRun stand = StandRun.replay("adversarial", StandMode.ACT, played)) {

      StandOutcome outcome =
          stand.drive(plan.script(Script.to("ABC-1", "DEPLOYED").within(WaitCeiling.LIMIT)));

      assumeThat(stand.evidence().replayLog().divergences())
          .as("jagt opened a turn the plan never answered:\n" + plan.describe())
          .isEmpty();
      String finding =
          plan.describe()
              + "\n"
              + plan.schedule(
                  AdversarialPlan.outcomeOf(
                      outcome.ending() == Ending.REACHED,
                      outcome.signals().stopTrigger(),
                      outcome.status()))
              + "\n"
              + outcome.describe();
      assertThat(outcome.ending()).as(finding).isIn(Ending.REACHED, Ending.STOPPED, Ending.HELD);
      assertThat(stand.evidence().violations()).as(finding).isEmpty();
      stand.passed();
    }
  }
}
