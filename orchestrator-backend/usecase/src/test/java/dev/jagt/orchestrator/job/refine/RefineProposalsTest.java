package dev.jagt.orchestrator.job.refine;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.job.refine.RefineSettings.Settings;
import dev.jagt.orchestrator.job.refine.RefineSettings.Threshold;
import dev.jagt.orchestrator.job.refine.change.Replay;
import dev.jagt.orchestrator.job.refine.proposal.ClassEvent;
import dev.jagt.orchestrator.job.refine.proposal.ClassLedger;
import dev.jagt.orchestrator.job.refine.proposal.Clusters;
import dev.jagt.orchestrator.job.refine.proposal.ItemClasses;
import dev.jagt.orchestrator.job.refine.proposal.Proposal;
import dev.jagt.orchestrator.job.refine.proposal.Removal;
import dev.jagt.orchestrator.job.refine.source.RefineItem;
import dev.jagt.orchestrator.port.host.Layout;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

class RefineProposalsTest {

  @TempDir private Path data;

  private final FakeClock clock = new FakeClock();
  private final Settings withCheckHome =
      new Settings(
          true,
          "",
          24,
          new Threshold(3, 30),
          3,
          180,
          Map.of("check", List.of("fitness.yml")),
          new Replay(List.of(), 30));

  private ClassLedger ledger;
  private RefineProposals proposals;

  @BeforeEach
  void proposalsOverTheLedger() {
    ledger = new ClassLedger(new JsonMapper(), new Layout(data, null));
    proposals = new RefineProposals(new ItemClasses(), ledger, new Clusters(clock));
  }

  @Test
  @Tag("scenario:refine/an-accepted-fix-matches-nothing")
  void namesTheRequestOfAnAcceptedFixNoItemMatched() {
    long accepted = clock.millis();
    ledger.record(new ClassEvent("stops-ci-loop", ClassEvent.Kind.ACCEPTED, accepted, "!7"));
    clock.advance(Duration.ofDays(200));

    assertThat(proposals.removals(withCheckHome))
        .containsExactly(new Removal("stops-ci-loop", "!7"));
  }

  @Test
  @Tag("scenario:refine/a-class-recurs")
  void proposesHomeOfClassItemsKeptOnThreeTasksBelongTo() {
    proposals.record(
        List.of(
            new RefineItem("stops", clock.millis(), "ABC-1", "ci loop", ""),
            new RefineItem("stops", clock.millis(), "ABC-2", "ci loop", ""),
            new RefineItem("stops", clock.millis(), "ABC-3", "ci loop", "")));

    List<Proposal> due = proposals.due(withCheckHome);

    assertThat(due).extracting(Proposal::home).containsExactly("check");
    assertThat(due.getFirst().cluster().key()).isEqualTo("stops-ci-loop");
  }

  @Test
  void proposesNothingWhereTheMappingHasNoRow() {
    proposals.record(
        List.of(
            new RefineItem("stops", clock.millis(), "ABC-1", "ci loop", ""),
            new RefineItem("stops", clock.millis(), "ABC-2", "ci loop", ""),
            new RefineItem("stops", clock.millis(), "ABC-3", "ci loop", "")));

    assertThat(proposals.due(Settings.defaults(true))).isEmpty();
  }

  @Test
  void proposesAtMostTheConfiguredNumberPerRun() {
    proposals.record(
        List.of(
            new RefineItem("stops", clock.millis(), "ABC-1", "x", ""),
            new RefineItem("stops", clock.millis(), "ABC-2", "security y", ""),
            new RefineItem("stops", clock.millis(), "ABC-3", "data z", "")));
    Settings settings =
        new Settings(
            true,
            "",
            24,
            new Threshold(3, 30),
            1,
            180,
            Map.of("check", List.of("fitness.yml")),
            new Replay(List.of(), 30));

    assertThat(proposals.due(settings)).hasSize(1);
  }
}
