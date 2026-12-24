package dev.jagt.orchestrator.job.refine.source;

import static dev.jagt.orchestrator.job.checker.wiring.TestCheckerLedgersBuilder.checkerLedgers;
import static dev.jagt.orchestrator.service.TestOrchestratorPathsBuilder.orchestratorPaths;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.config.role.RoleDefinition;
import dev.jagt.orchestrator.config.role.RoleFiles;
import dev.jagt.orchestrator.flow.Checkers;
import dev.jagt.orchestrator.job.checker.wiring.CheckerLedgers;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.assistant.TicketTexts;
import dev.jagt.orchestrator.service.role.RoleKit;
import dev.jagt.orchestrator.service.role.RoleKits;
import dev.jagt.orchestrator.service.role.RoleSettings;
import dev.jagt.orchestrator.task.acceptance.AcceptanceEnding;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CheckerFailuresSourceTest {

  private CheckerLedgers ledgers;
  private CheckerFailuresSource source;

  @BeforeEach
  void sourceOverTheAcceptanceKit(@TempDir Path root) {
    OrchestratorPaths paths = orchestratorPaths().withRoot(root).build();
    ledgers = checkerLedgers().build(paths, mock(TicketTexts.class));
    RoleKit kit =
        new RoleKit(
            new RoleSettings(
                RoleDefinition.absent(Checkers.ACCEPTANCE), mock(ConfigService.class), paths),
            new RoleFiles(paths, Checkers.ACCEPTANCE));
    source = new CheckerFailuresSource(new RoleKits(List.of(kit)), ledgers);
  }

  @Test
  @Tag("scenario:refine/acceptance-failures-are-recorded")
  void collectsTheChecksThatEndedNotMetOrFailed() {
    ledgers.records("acceptance").put("ABC-41", "d", "s", AcceptanceEnding.NOT_MET, "");
    ledgers.records("acceptance").put("ABC-42", "d", "s", AcceptanceEnding.FAILED, "");
    ledgers.records("acceptance").put("ABC-43", "d", "s", AcceptanceEnding.PASSED, "");

    List<RefineItem> read = source.since(0);

    assertThat(read)
        .extracting(RefineItem::task, RefineItem::subject)
        .containsExactlyInAnyOrder(
            tuple("ABC-41", "acceptance NOT_MET"), tuple("ABC-42", "acceptance FAILED"));
  }

  @Test
  void collectsNothingEndedAtOrBeforeTheCursor() {
    ledgers.records("acceptance").put("ABC-41", "d", "s", AcceptanceEnding.NOT_MET, "");

    assertThat(source.since(new FakeClock().millis())).isEmpty();
  }
}
