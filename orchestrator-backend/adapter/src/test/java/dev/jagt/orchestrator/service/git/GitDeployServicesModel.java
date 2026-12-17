package dev.jagt.orchestrator.service.git;

import static dev.jagt.orchestrator.service.git.GitServicesModel.removal;

import dev.jagt.orchestrator.port.host.Processes;

public final class GitDeployServicesModel {

  private GitDeployServicesModel() {}

  public static DeployState deployState(GitCommands commands, DeployWorktreePaths paths) {
    return new DeployState(commands, paths, new WorktreeConflicts(commands));
  }

  public static DeployLeftovers leftovers(
      GitCommands commands, DeployWorktreePaths paths, Processes runner) {
    return new DeployLeftovers(commands, deployState(commands, paths), removal(commands, runner));
  }

  public static GitDeploy deploy(
      GitCommands commands, DeployWorktreePaths paths, Processes runner) {
    return new GitDeploy(
        commands,
        deployState(commands, paths),
        leftovers(commands, paths, runner),
        new WorktreeConflicts(commands),
        removal(commands, runner));
  }

  public static RevertState revertState(GitCommands commands, DeployWorktreePaths paths) {
    return new RevertState(commands, paths, new WorktreeConflicts(commands));
  }

  public static GitRevert revert(
      GitCommands commands, DeployWorktreePaths paths, Processes runner) {
    return new GitRevert(
        commands,
        revertState(commands, paths),
        new WorktreeConflicts(commands),
        removal(commands, runner));
  }
}
