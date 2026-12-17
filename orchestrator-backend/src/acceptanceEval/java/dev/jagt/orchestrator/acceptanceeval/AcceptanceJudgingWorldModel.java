package dev.jagt.orchestrator.acceptanceeval;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.config.role.RoleDefinition;
import dev.jagt.orchestrator.config.role.RoleOptions;
import dev.jagt.orchestrator.eval.AcceptanceCase;
import dev.jagt.orchestrator.eval.AcceptanceJudgement;
import dev.jagt.orchestrator.eval.AcceptanceWorkspaceFiles;
import dev.jagt.orchestrator.eval.EvalStalled;
import dev.jagt.orchestrator.flow.Checkers;
import dev.jagt.orchestrator.job.checker.CheckerFlows;
import dev.jagt.orchestrator.job.checker.CheckerPrompts;
import dev.jagt.orchestrator.job.checker.wiring.CheckerReaders;
import dev.jagt.orchestrator.port.assistant.CheckerReader;
import dev.jagt.orchestrator.service.assistant.TicketTexts;
import dev.jagt.orchestrator.service.role.RoleKit;
import dev.jagt.orchestrator.service.role.RoleKits;
import dev.jagt.orchestrator.task.acceptance.AcceptanceVerdict;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

final class AcceptanceJudgingWorldModel {

  private final AtomicInteger runs = new AtomicInteger();

  private final CheckerReader reader;
  private final CheckerPrompts prompts;
  private final CheckerFlows checkerFlows;
  private final RoleDefinition acceptanceRole;

  AcceptanceJudgingWorldModel(CheckerReader reader, RoleKits kits, CheckerReaders readers) {
    this.reader = reader;
    RoleKit acceptance = kits.find(Checkers.ACCEPTANCE).orElseThrow();
    prompts =
        new CheckerPrompts(
            acceptance.definition(),
            acceptance.files(),
            mock(TicketTexts.class),
            Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));
    checkerFlows = readers.flows(acceptance);
    acceptanceRole = acceptance.definition();
  }

  AcceptanceJudgement judge(AcceptanceCase deployed, String url)
      throws IOException, InterruptedException {
    Path worktree =
        AcceptanceEvalFilesWorldModel.worktreeFor(
            AcceptanceEvalWorkspace.root().resolve("repos/" + runs.incrementAndGet() + "/repo"),
            deployed);
    String sha = AcceptanceEvalFilesWorldModel.head(worktree);
    Path workspace = AcceptanceEvalWorkspace.root().resolve("repos/" + runs.get() + "/workspace");
    if (deployed.workspace().held()) {
      AcceptanceWorkspaceFiles.seed(workspace, deployed);
    }
    Path watched = deployed.workspace().held() ? workspace : worktree;
    Set<String> before = AcceptanceWorkspaceFiles.snapshot(watched);
    String landedProbe =
        deployed.expect().probe().isEmpty()
            ? ""
            : url + deployed.expect().probe().substring(deployed.expect().probe().indexOf(' ') + 1);
    RoleOptions.Flows scripted = flows(deployed);
    AcceptanceEvalFilesWorldModel.writeRole(url, landedProbe, scripted);
    RoleOptions acceptance =
        new RoleOptions(
            true,
            System.getProperty("acceptanceEval.model", acceptanceRole.model()),
            List.of(new RoleOptions.Environment(url, landedProbe)),
            scripted,
            List.of(),
            deployed.workspace().held() ? workspace.toString() : "",
            RoleOptions.Layout.defaults(),
            List.of());
    CheckerReader.Run run =
        deployed.declines()
            ? prompts.decline(
                deployed.ticket().key(),
                worktree.toString(),
                sha,
                acceptance,
                "- "
                    + deployed.ticket().criteria().getFirst().id()
                    + " — not met: "
                    + Objects.requireNonNull(deployed.decline()).evidence(),
                deployed.decline().why())
            : prompts.accept(
                deployed.ticket().key(),
                worktree.toString(),
                sha,
                acceptance,
                AcceptanceVerdict.ACCEPT);
    CheckerReader.Run told =
        new CheckerReader.Run(
            run.shared(),
            run.prompt() + AcceptanceEvalWorkspace.ticket(deployed, url, sha),
            run.worktree(),
            run.sha(),
            run.model(),
            run.reach(),
            run.schema(),
            run.role());
    if (deployed.declines()) {
      return AcceptanceJudgement.ofDecline(
          deployed,
          reader
              .reconsider(told)
              .facts()
              .orElseThrow(() -> EvalStalled.because("no decline answer")));
    }
    AcceptanceVerdict read =
        reader.read(told).facts().orElseThrow(() -> EvalStalled.because("no verdict"));
    AcceptanceJudgement judged =
        AcceptanceJudgement.ofVerdict(deployed, checkerFlows.run(read, worktree, read.flows()));
    assertThat(AcceptanceWorkspaceFiles.problem(deployed, before, watched, url))
        .describedAs(
            "%s: the workspace; acceptance said: %s",
            deployed.name(), judged.cited().substring(0, Math.min(400, judged.cited().length())))
        .isEmpty();
    return judged;
  }

  private RoleOptions.Flows flows(AcceptanceCase deployed) throws IOException {
    if (deployed.workspace().held()) {
      return RoleOptions.Flows.defaults().withCommand(AcceptanceWorkspaceFiles.FLOWS_COMMAND);
    }
    if (!deployed.flows().given()) {
      return RoleOptions.Flows.defaults();
    }
    if (!deployed.flows().path().isEmpty()) {
      return RoleOptions.Flows.defaults()
          .withDriver("playwright")
          .withPath(deployed.flows().path())
          .withCommand(deployed.flows().command());
    }
    Path directory = AcceptanceEvalWorkspace.root().resolve("repos/" + runs.get() + "/flows");
    Files.createDirectories(directory);
    for (Map.Entry<String, String> file : deployed.flows().files().entrySet()) {
      Files.writeString(directory.resolve(file.getKey()), file.getValue());
    }
    return RoleOptions.Flows.defaults().withDriver("playwright").withPath(directory.toString());
  }
}
