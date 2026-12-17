package dev.jagt.orchestrator.service.project;

import static dev.jagt.orchestrator.service.TestConfigServiceBuilder.configService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RepositoryReadingTest {

  private final FakeHost host = FakeHost.machine();

  @TempDir private Path root;

  private final Processes git = mock(Processes.class);
  private final Processes bareGit = mock(Processes.class, _ -> new Processes.Result(1, "", ""));

  private ConfigService config;
  private RepositoryReading reader;
  private RepositoryReading bareReader;
  private Path repo;

  @BeforeEach
  void wireReader() throws Exception {
    config =
        configService()
            .withRoot(root)
            .withYaml("orchestrator:\n  projects: {}\n")
            .build(mock(AgentTranscript.class));
    repo = Files.createDirectories(root.resolve("billing"));
    doReturn(new Processes.Result(0, repo + "\n", ""))
        .when(bareGit)
        .run(any(), any(), argThat(command -> command.contains("--show-toplevel")));
    bareReader = new RepositoryReading(config, bareGit, _ -> List.of(), host);
    Files.createDirectories(repo.resolve(".git"));
    doReturn(new Processes.Result(0, "origin/main\n", "")).when(git).run(any(), any(), anyList());
    when(git.run(any(), any(), argThat(command -> command.contains("--show-toplevel"))))
        .thenReturn(new Processes.Result(0, repo + "\n", ""));
    reader = new RepositoryReading(config, git, _ -> List.of(), host);
  }

  @Nested
  class ThePath {
    @Test
    void refusesFolderInsideRepositoryAndNamesTheRepositoryToAddInstead() throws Exception {
      Path docs = Files.createDirectories(repo.resolve("docs"));
      doReturn(new Processes.Result(0, repo + "\n", "")).when(git).run(any(), any(), anyList());

      ProjectSetup.Reading reading = reader.read(docs.toString(), null);

      assertThat(reading.ready()).isFalse();
      assertThat(reading.lines())
          .extracting(ProjectSetup.Line::text)
          .anyMatch(text -> text.contains(repo.toString()));
    }

    @Test
    void readsAnOriginWithoutTheCredentialsItCarries() throws Exception {
      doReturn(new Processes.Result(0, "https://user:secret@host.test/g/p.git\n", ""))
          .when(git)
          .run(any(), any(), anyList());
      doReturn(new Processes.Result(0, repo + "\n", ""))
          .when(git)
          .run(any(), any(), argThat(command -> command.contains("--show-toplevel")));

      ProjectSetup.Reading reading = reader.read(repo.toString(), null);

      assertThat(reading.lines())
          .extracting(ProjectSetup.Line::text)
          .contains("a git repository, origin https://host.test/g/p.git");
    }

    @Test
    void saysGitCouldNotReadRepositoryItRefusesForItsOwnership() throws Exception {
      when(git.run(any(), any(), anyList()))
          .thenReturn(
              new Processes.Result(
                  128, "", "fatal: detected dubious ownership in repository at '/x'\nmore"));

      ProjectSetup.Reading reading = reader.read(repo.toString(), null);

      assertThat(reading.lines())
          .extracting(ProjectSetup.Line::text)
          .containsExactly(
              "git could not read "
                  + repo
                  + ": fatal: detected dubious ownership in repository at '/x'");
    }

    @Test
    void readsNoDirectoryWhereThePathLeadsNowhereAndKeysItByItsLowerCasedName() {
      Path missing = root.resolve("Ledger");

      ProjectSetup.Reading reading = reader.read(missing.toString(), null);

      assertThat(reading.ready()).isFalse();
      assertThat(reading.key()).isEqualTo("ledger");
      assertThat(reading.lines())
          .extracting(ProjectSetup.Line::text)
          .containsExactly("no directory at " + missing);
    }

    @Test
    void readsFolderThatIsNoRepositoryAsSuch() throws Exception {
      Path folder = Files.createDirectories(root.resolve("notes"));
      doReturn(new Processes.Result(128, "", "fatal: not a git repository"))
          .when(git)
          .run(any(), any(), anyList());

      ProjectSetup.Reading reading = reader.read(folder.toString(), null);

      assertThat(reading.lines())
          .extracting(ProjectSetup.Line::text)
          .containsExactly("not a git repository");
    }

    @ParameterizedTest
    @CsvSource({"0,'',''", "2,'','error: No such remote origin'"})
    void readsRepositoryWithoutAnOriginAsNotReady(int exit, String stdout, String stderr)
        throws Exception {
      doReturn(new Processes.Result(exit, stdout, stderr))
          .when(bareGit)
          .run(any(), any(), argThat(command -> command.contains("get-url")));

      ProjectSetup.Reading reading = bareReader.read(repo.toString(), null);

      assertThat(reading.lines())
          .extracting(ProjectSetup.Line::text)
          .contains("no remote named origin");
    }

    @Test
    void saysGitCouldNotReadTheRemoteWhereItFailsForAnotherReason() throws Exception {
      doReturn(new Processes.Result(1, "", "fatal: broken config\nmore"))
          .when(bareGit)
          .run(any(), any(), argThat(command -> command.contains("get-url")));

      ProjectSetup.Reading reading = bareReader.read(repo.toString(), null);

      assertThat(reading.lines())
          .extracting(ProjectSetup.Line::text)
          .contains("git could not read the remote of " + repo + ": fatal: broken config");
    }

    @Test
    void readsRepositoryAnotherProjectAlreadyPointsAtAsNotReady() throws Exception {
      Files.writeString(
          root.resolve("jagt.yml"),
          "orchestrator:\n  projects:\n    web: {path: \""
              + repo
              + "\", baseBranch: origin/main}\n");

      ProjectSetup.Reading reading = reader.read(repo.toString(), null);

      assertThat(reading.ready()).isFalse();
      assertThat(reading.lines())
          .extracting(ProjectSetup.Line::text)
          .contains("a project already points here");
    }
  }

  @Nested
  class ItsBranches {
    @ParameterizedTest
    @CsvSource({"main", "master"})
    void readsRepositoryWithNoRemoteFromItsLocalBranches(String branch) throws Exception {
      doReturn(new Processes.Result(0, "", ""))
          .when(bareGit)
          .run(any(), any(), argThat(command -> command.contains("remote") && command.size() == 4));
      doReturn(new Processes.Result(0, branch + "\n", ""))
          .when(bareGit)
          .run(any(), any(), argThat(command -> command.contains(branch)));
      doReturn(new Processes.Result(0, branch + "\ndev\n", ""))
          .when(bareGit)
          .run(any(), any(), argThat(command -> command.contains("for-each-ref")));

      ProjectSetup.Reading reading = bareReader.read(repo.toString(), null);

      assertThat(reading.ready()).isTrue();
      assertThat(reading.baseBranch()).isEqualTo(branch);
      assertThat(reading.deployBranches()).containsExactly("dev");
    }

    @Test
    void readsWhatTheEntryWouldSayFromTheOriginsHeadTheDeployBranchAndTheBuildScript()
        throws Exception {
      doReturn(new Processes.Result(0, "git@host.test:g/p.git\n", ""))
          .when(bareGit)
          .run(any(), any(), argThat(command -> command.contains("get-url")));
      doReturn(new Processes.Result(0, "origin/trunk\n", ""))
          .when(bareGit)
          .run(any(), any(), argThat(command -> command.contains("symbolic-ref")));
      doReturn(new Processes.Result(0, "origin/HEAD\norigin/trunk\norigin/dev\n", ""))
          .when(bareGit)
          .run(any(), any(), argThat(command -> command.contains("for-each-ref")));
      RepositoryReading scripted =
          new RepositoryReading(config, bareGit, _ -> List.of("./gradlew", "test"), host);

      ProjectSetup.Reading reading = scripted.read(repo.toString(), null);

      assertThat(reading.ready()).isTrue();
      assertThat(reading.baseBranch()).isEqualTo("origin/trunk");
      assertThat(reading.deployBranch()).isEqualTo("dev");
      assertThat(reading.verifyCommand()).containsExactly("./gradlew", "test");
      assertThat(reading.lines())
          .extracting(ProjectSetup.Line::text)
          .contains("tasks are cut from origin/trunk", "no project points here yet");
    }

    @Test
    void offersTheRemotesBranchesExceptItsHeadAndTheBaseAndPrefillsTheFirstConventionalOne()
        throws Exception {
      doReturn(new Processes.Result(0, "origin/main\n", ""))
          .when(bareGit)
          .run(any(), any(), argThat(command -> command.contains("symbolic-ref")));
      doReturn(
              new Processes.Result(
                  0, "origin\norigin/main\norigin/feature-x\norigin/staging\norigin/develop\n", ""))
          .when(bareGit)
          .run(any(), any(), argThat(command -> command.contains("for-each-ref")));

      ProjectSetup.Reading reading = bareReader.read(repo.toString(), null);

      assertThat(reading.deployBranch()).isEqualTo("develop");
      assertThat(reading.deployBranches()).containsExactly("feature-x", "staging", "develop");
    }

    @Test
    void prefillsNoDeployBranchWhereNoRemoteBranchIsConventionalOne() throws Exception {
      doReturn(new Processes.Result(0, "origin/main\n", ""))
          .when(bareGit)
          .run(any(), any(), argThat(command -> command.contains("symbolic-ref")));
      doReturn(new Processes.Result(0, "origin/main\norigin/feature-x\n", ""))
          .when(bareGit)
          .run(any(), any(), argThat(command -> command.contains("for-each-ref")));

      ProjectSetup.Reading reading = bareReader.read(repo.toString(), null);

      assertThat(reading.deployBranch()).isEmpty();
      assertThat(reading.deployBranches()).containsExactly("feature-x");
    }

    @ParameterizedTest
    @CsvSource({"origin/main", "origin/master"})
    void fallsBackToTheConventionalOriginBranchWhereTheRemoteNamesNoHead(String branch)
        throws Exception {
      doReturn(new Processes.Result(0, "git@host.test:g/p.git\n", ""))
          .when(bareGit)
          .run(any(), any(), argThat(command -> command.contains("get-url")));
      doReturn(new Processes.Result(0, "abc\n", ""))
          .when(bareGit)
          .run(any(), any(), argThat(command -> command.contains(branch)));

      ProjectSetup.Reading reading = bareReader.read(repo.toString(), null);

      assertThat(reading.baseBranch()).isEqualTo(branch);
      assertThat(reading.deployBranch()).isEmpty();
      assertThat(reading.verifyCommand()).isEmpty();
    }

    @Test
    void readsRepositoryWithNoBranchToCutTasksFromAsNotReady() throws Exception {
      doReturn(new Processes.Result(0, "git@host.test:g/p.git\n", ""))
          .when(bareGit)
          .run(any(), any(), argThat(command -> command.contains("get-url")));

      ProjectSetup.Reading reading = bareReader.read(repo.toString(), null);

      assertThat(reading.ready()).isFalse();
      assertThat(reading.baseBranch()).isEmpty();
      assertThat(reading.lines())
          .extracting(ProjectSetup.Line::text)
          .contains("no origin/main or origin/master to cut tasks from");
    }
  }
}
