package dev.jagt.orchestrator.job.fault;

import static dev.jagt.orchestrator.capability.repo.TestRemoveRepoCapabilityBuilder.removeRepoCapability;
import static dev.jagt.orchestrator.capability.repo.TestRepoCapabilityBuilder.repoCapability;

import dev.jagt.orchestrator.capability.deploy.GitCaseFacts;
import dev.jagt.orchestrator.capability.repo.RemoveRepoCapability;
import dev.jagt.orchestrator.capability.repo.RepoCapability;
import dev.jagt.orchestrator.capability.session.HandOffCapability;
import dev.jagt.orchestrator.capability.session.RefreshFilesCapability;
import dev.jagt.orchestrator.capability.session.RespawnCapability;
import dev.jagt.orchestrator.capability.stop.LiftCapability;
import dev.jagt.orchestrator.flow.capability.TaskCapability;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.service.AgentSessions;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.RepoAttach;
import dev.jagt.orchestrator.service.SessionTyping;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.WorktreeSetup;
import dev.jagt.orchestrator.service.deploy.DeployTargets;
import dev.jagt.orchestrator.service.git.GitCommands;
import dev.jagt.orchestrator.service.relay.SessionRelay;
import dev.jagt.orchestrator.service.repo.RepoDeparture;
import dev.jagt.orchestrator.service.stop.StopLifts;
import dev.jagt.orchestrator.service.turn.StepRelay;
import java.util.List;
import java.util.stream.Stream;
import org.mockito.Mockito;

/** The verbs that act on a task's session, over collaborators no schedule scripts. */
final class FaultSessionVerbsModel {

  private final DeployTargets deployTargets =
      FaultUnscriptedModel.port(DeployTargets.class, "deploy targets");
  private final GitCaseFacts gitCaseFacts = FaultUnscriptedModel.port(GitCaseFacts.class, "git");
  private final AgentSessions agentSessions =
      FaultUnscriptedModel.port(AgentSessions.class, "sessions");
  private final SessionTyping sessionTyping =
      FaultUnscriptedModel.port(SessionTyping.class, "typing");
  private final WorktreeSetup worktreeSetup =
      FaultUnscriptedModel.port(WorktreeSetup.class, "worktree setup");
  private final GitCommands gitCommands = FaultUnscriptedModel.port(GitCommands.class, "git");
  private final StopLifts stopLifts = FaultUnscriptedModel.port(StopLifts.class, "lifts");
  private final SessionRelay sessionRelay =
      FaultUnscriptedModel.port(SessionRelay.class, "session relay");

  private final RepoAttach repoAttach = FaultUnscriptedModel.port(RepoAttach.class, "repo attach");
  private final StepRelay stepRelay = FaultUnscriptedModel.port(StepRelay.class, "step relay");
  private final CodeHost codeHost = FaultUnscriptedModel.port(CodeHost.class, "code host");
  private final RepoDeparture repoDeparture =
      FaultUnscriptedModel.port(RepoDeparture.class, "repo departure");

  List<TaskCapability> build(StateService state, ConfigService config) {
    RepoCapability add = repoCapability().build(config, state, repoAttach, stepRelay);
    RemoveRepoCapability remove = removeRepoCapability().build(state, codeHost, repoDeparture);
    return List.of(
        new HandOffCapability(state, deployTargets, gitCaseFacts, agentSessions, sessionTyping),
        new RefreshFilesCapability(state, config, worktreeSetup, gitCommands),
        new RespawnCapability(agentSessions),
        new LiftCapability(stopLifts, sessionRelay),
        add,
        remove);
  }

  void close() {
    Stream.of(
            deployTargets,
            gitCaseFacts,
            agentSessions,
            sessionTyping,
            worktreeSetup,
            gitCommands,
            stopLifts,
            sessionRelay,
            repoAttach,
            stepRelay,
            codeHost,
            repoDeparture)
        .forEach(Mockito.framework()::clearInlineMock);
  }
}
