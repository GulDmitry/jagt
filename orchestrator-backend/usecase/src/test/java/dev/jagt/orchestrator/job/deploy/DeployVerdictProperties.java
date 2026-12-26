package dev.jagt.orchestrator.job.deploy;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.job.deploy.DeployVerdict.State;
import dev.jagt.orchestrator.port.codehost.CommitPipeline;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.ForAll;
import net.jqwik.api.From;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;
import net.jqwik.api.Tag;
import net.jqwik.api.constraints.IntRange;
import net.jqwik.api.constraints.Size;

@Tag("scenario:deploy-check/the-newest-containing-pipeline-is-still-red")
class DeployVerdictProperties {

  @Provide
  Arbitrary<Reading<CommitPipeline>> anyReading() {
    return Arbitraries.of("success", "failed", "running", "none", "unknown", "unreadable")
        .map(word ->
            "unreadable".equals(word)
                ? new Reading.Unreadable<>(Observation.Cause.FAILED)
                : new Reading.Read<>(new CommitPipeline(word, "")));
  }

  @Provide
  Arbitrary<Reading<CommitPipeline>> readingNotRed() {
    return anyReading()
        .filter(reading ->
            !(reading instanceof Reading.Read<CommitPipeline> read
                && "failed".equals(read.value().status())));
  }

  @Property
  void greenWhenEveryPipelineIsGreen(@ForAll @IntRange(min = 1, max = 5) int count) {
    List<Reading<CommitPipeline>> holding =
        Collections.nCopies(count, new Reading.Read<>(new CommitPipeline("success", "")));

    assertThat(DeployVerdict.over(holding).state()).isEqualTo(State.GREEN);
  }

  @Property
  void redWhenTheNewestPipelineIsRed(
      @ForAll @Size(max = 5) List<@From("anyReading") Reading<CommitPipeline>> older) {
    List<Reading<CommitPipeline>> holding = new ArrayList<>(older);
    holding.add(new Reading.Read<>(new CommitPipeline("failed", "")));

    assertThat(DeployVerdict.over(holding).state()).isEqualTo(State.RED);
  }

  @Property
  void notRedWhenTheNewestPipelineIsGreen(
      @ForAll @Size(max = 5) List<@From("anyReading") Reading<CommitPipeline>> older) {
    List<Reading<CommitPipeline>> holding = new ArrayList<>(older);
    holding.add(new Reading.Read<>(new CommitPipeline("success", "")));

    assertThat(DeployVerdict.over(holding).state()).isNotEqualTo(State.RED);
  }

  @Property
  void notGreenWhenOnePipelineRunsAndNoneIsRed(
      @ForAll @Size(max = 5) List<@From("readingNotRed") Reading<CommitPipeline>> others) {
    List<Reading<CommitPipeline>> holding = new ArrayList<>(others);
    holding.add(new Reading.Read<>(new CommitPipeline("running", "")));

    assertThat(DeployVerdict.over(holding).state()).isIn(State.PENDING, State.UNREADABLE);
  }

  @Property
  void unreadableWhenOnePipelineCannotBeReadAndNoneIsRed(
      @ForAll @Size(max = 5) List<@From("readingNotRed") Reading<CommitPipeline>> others) {
    List<Reading<CommitPipeline>> holding = new ArrayList<>(others);
    holding.add(new Reading.Unreadable<>(Observation.Cause.UNREACHED));

    assertThat(DeployVerdict.over(holding).state()).isEqualTo(State.UNREADABLE);
  }
}
