package dev.jagt.orchestrator.service.git;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.adapter.ProcessRunner;
import dev.jagt.orchestrator.adapter.agent.role.SharedKnowledgeFiles;
import dev.jagt.orchestrator.adapter.process.ChildProcesses;
import dev.jagt.orchestrator.port.host.Processes;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ChangedFilesAgentFileLinesTest {

  @TempDir private Path dir;
  private final Processes runner = new ProcessRunner(new ChildProcesses());
  private final GitCommands commands = GitServicesModel.commands(runner);
  private final SharedKnowledgeFiles agent = new SharedKnowledgeFiles();
  private final DiffReads diffReads = new DiffReads(commands, agent, new BoundedGit(runner));
  private final ChangedFiles changedFiles = new ChangedFiles(commands, agent, diffReads);

  @Test
  void countsTheLinesTheTaskAddedToTheAgentFileCommittedAndNot() throws Exception {
    Path repo = GitRepos.bareClone(runner, dir, "repo");
    Files.writeString(repo.resolve("AGENTS.md"), "build: ./gradlew test\n");
    GitRepos.commit(runner, repo, "init");
    GitRepos.git(runner, repo, "push", "-q", "origin", "main");
    Files.writeString(repo.resolve("AGENTS.md"), "build: ./gradlew test\nregistry: local\n");
    GitRepos.git(runner, repo, "commit", "-qam", "ABC-42 Name the registry");
    Files.writeString(
        repo.resolve("AGENTS.md"), "build: ./gradlew test\nregistry: local\ninfra: its own repo\n");
    Files.writeString(repo.resolve("other.md"), "not the agent file\n");

    int added = changedFiles.agentFileLinesAdded(repo, repo, "main");

    assertThat(added).isEqualTo(2);
  }

  @Test
  void countsNoLinesForAnAgentFileLineTheTaskOnlyEdited() throws Exception {
    Path repo = GitRepos.bareClone(runner, dir, "repo");
    Files.writeString(repo.resolve("AGENTS.md"), "build: ./gradlew test\nsee: docs/old.md\n");
    GitRepos.commit(runner, repo, "init");
    GitRepos.git(runner, repo, "push", "-q", "origin", "main");
    Files.writeString(repo.resolve("AGENTS.md"), "build: ./gradlew test\nsee: docs\n");

    int added = changedFiles.agentFileLinesAdded(repo, repo, "main");

    assertThat(added).isZero();
  }

  @Test
  void countsNoLinesForAnAgentFileTheTaskOnlyShortened() throws Exception {
    Path repo = GitRepos.bareClone(runner, dir, "repo");
    Files.writeString(repo.resolve("AGENTS.md"), "build: ./gradlew test\nsee: docs/old.md\n");
    GitRepos.commit(runner, repo, "init");
    GitRepos.git(runner, repo, "push", "-q", "origin", "main");
    Files.writeString(repo.resolve("AGENTS.md"), "build: ./gradlew test\n");

    int added = changedFiles.agentFileLinesAdded(repo, repo, "main");

    assertThat(added).isZero();
  }

  @Test
  void countsOnlyTheLinesBeyondTheOnesTheTaskReplaced() throws Exception {
    Path repo = GitRepos.bareClone(runner, dir, "repo");
    Files.writeString(repo.resolve("AGENTS.md"), "build: ./gradlew test\nsee: docs/old.md\n");
    GitRepos.commit(runner, repo, "init");
    GitRepos.git(runner, repo, "push", "-q", "origin", "main");
    Files.writeString(
        repo.resolve("AGENTS.md"), "build: ./gradlew test\nsee: docs\nregistry: local\n");

    int added = changedFiles.agentFileLinesAdded(repo, repo, "main");

    assertThat(added).isEqualTo(1);
  }

  @Test
  void countsNoLinesForAnAgentFileThatTurnedBinary() throws Exception {
    Path repo = GitRepos.bareClone(runner, dir, "repo");
    Files.writeString(repo.resolve("AGENTS.md"), "build: ./gradlew test\n");
    GitRepos.commit(runner, repo, "init");
    GitRepos.git(runner, repo, "push", "-q", "origin", "main");
    Files.write(repo.resolve("AGENTS.md"), new byte[] {0, 1, 2, 0});

    int added = changedFiles.agentFileLinesAdded(repo, repo, "main");

    assertThat(added).isZero();
  }
}
