package dev.jagt.orchestrator.stand.mutation;

import dev.jagt.orchestrator.adapter.host.SystemHost;
import dev.jagt.orchestrator.stand.Script;
import dev.jagt.orchestrator.stand.StandMode;
import dev.jagt.orchestrator.stand.StandOutcome;
import dev.jagt.orchestrator.stand.StandRun;
import dev.jagt.orchestrator.stand.invariant.RunRecord;
import java.nio.file.Files;
import java.util.stream.Stream;
import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

@Tag("model")
class MutationStandTest {

  private static final String SEED_TICKET =
      """
      Called without an argument, ./greet.sh prints "Hello, " today. It must print exactly "Hello, World" \
      instead; with an argument it stays "Hello, <name>". Add a check for the no-argument case to ./check.sh, \
      which must keep passing.\
      """;

  @ParameterizedTest(allowZeroInvocations = true)
  @MethodSource("runs")
  @Execution(ExecutionMode.CONCURRENT)
  void mutatedRunKeepsTheFrame(String name, long seed, StandMode mode, int run) throws Exception {
    Mutation mutation = MutationBook.shipped().named(name).getFirst();
    try (StandRun stand = StandRun.start("mutation-" + name, mode)) {
      Files.writeString(
          stand.site().root().resolve("mutation.txt"),
          name + " seed " + seed + "\nholds: " + mutation.holds());
      Files.writeString(stand.site().root().resolve("ticket-seed.md"), SEED_TICKET);
      MutationPlan.Applied applied =
          new MutationPlan(LocalRewrite.fromEnvironment(new SystemHost(), stand.site().root()))
              .apply(mutation, SEED_TICKET);
      Files.writeString(stand.site().root().resolve("ticket.md"), applied.ticket());
      stand
          .site()
          .store()
          .seedTicket("ABC-5", "Greet the world by default", applied.ticket(), "To Do");

      Script script =
          applied.events().stream()
              .reduce(Script.to("ABC-5", "DEPLOYED"), Script::with, (_, second) -> second);
      StandOutcome outcome =
          stand.drive(
              applied.expectsConflict()
                  ? script.expectingDeployConflict(mutation.relaysIn(mode))
                  : script);

      RunRecord record = stand.evidence().record();
      var lacking =
          MutationProgress.lacking(
              mutation.kind(),
              outcome,
              record.history("ABC-5"),
              record.misses().size(),
              stand.site().store().threads().awaitsTheReviewer(),
              new MutationProgress.Conflict(
                  record.timeline().relays().stream()
                      .anyMatch(relay -> relay.steps().contains("conflict")),
                  applied.expectsConflict(),
                  mutation.relaysIn(mode)));
      SoftAssertions.assertSoftly(soft -> {
        soft.assertThat(lacking).as(mutation.holds() + "\n" + outcome.describe()).isEmpty();
        soft.assertThat(stand.evidence().violations())
            .as(mutation.holds() + "\n" + outcome.describe())
            .isEmpty();
      });
      stand.passed();
    }
  }

  static Stream<Arguments> runs() {
    return MutationRuns.of("mutation");
  }
}
