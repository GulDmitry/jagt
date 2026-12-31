package dev.jagt.orchestrator.job.checker;

import static dev.jagt.orchestrator.job.TestAcceptanceVerdictBuilder.acceptanceVerdict;
import static dev.jagt.orchestrator.job.checker.TestAnswerBuilder.answer;
import static dev.jagt.orchestrator.job.checker.TestCheckerCheckJobBuilder.checkerCheckJob;
import static dev.jagt.orchestrator.service.TestOrchestratorPathsBuilder.orchestratorPaths;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.job.checker.CheckerReads.CheckedVerdict;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.port.codehost.DeployJob;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.assistant.TicketTexts;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.util.Optional;

public final class CheckerCheckWorldModel {

  private final ConfigService config = mock(ConfigService.class);
  private final CheckerReads reader = mock(CheckerReads.class);
  private final CheckerOutcomes outcomes = mock(CheckerOutcomes.class);
  private final TicketTexts tickets = mock(TicketTexts.class);
  private final CodeHost codeHost = mock(CodeHost.class);
  private final Path root;
  private final OrchestratorPaths paths;

  public CheckerCheckWorldModel(Path folder) {
    root = folder;
    paths = orchestratorPaths().withRoot(root).build();
    when(config.load()).thenReturn(checkerCheckJob().config());
    when(reader.check(any(), any(), any(), any(), anyInt()))
        .thenReturn(new CheckedVerdict(answer().of(acceptanceVerdict().build()), ""));
    when(codeHost.deployJobOn(any(), any(), any())).thenReturn(new Reading.Gone<>());
  }

  public JobOutcome run(TaskState task) {
    return run(Path.of("../../roles/acceptance/role.yml.dist"), task);
  }

  public JobOutcome run(Path roleFile, TaskState task) {
    return checkerCheckJob()
        .withRoleFile(roleFile)
        .build(config, paths, reader, outcomes, tickets, codeHost, new FakeClock())
        .run("ABC-42", task);
  }

  public void deployJob(DeployJob job) {
    when(codeHost.deployJobOn(any(), any(), any())).thenReturn(new Reading.Read<>(job));
  }

  public ConfigService config() {
    return config;
  }

  public CheckerReads reader() {
    return reader;
  }

  public CheckerOutcomes outcomes() {
    return outcomes;
  }

  public void ticketText(Optional<String> text) {
    when(tickets.of("ABC-42")).thenReturn(text);
  }

  public Path root() {
    return root;
  }
}
