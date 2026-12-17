package dev.jagt.orchestrator.service.project;

import static dev.jagt.orchestrator.service.TestConfigPathsBuilder.configPaths;
import static dev.jagt.orchestrator.service.TestConfigServiceBuilder.configService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.config.source.ConfigSource;
import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ProjectSetupTest {

  private final FakeHost host = FakeHost.machine();

  @TempDir private Path root;

  private final Processes git = mock(Processes.class);
  private final Processes bareGit = mock(Processes.class, _ -> new Processes.Result(1, "", ""));

  private Path configFile;
  private OrchestratorPaths paths;
  private ConfigService config;
  private ProjectSetup setup;
  private ProjectSetup bareSetup;
  private Path confFolder;
  private Path repo;
  private ProjectSetup.Entry billingEntry;

  @BeforeEach
  void wireSetup() throws Exception {
    confFolder = Files.createDirectories(root.resolve("conf"));
    config =
        configService()
            .withRoot(confFolder)
            .withYaml("orchestrator:\n  projects: {}\n")
            .build(mock(AgentTranscript.class));
    configFile = confFolder.resolve("jagt.yml");
    repo = Files.createDirectories(root.resolve("billing"));
    Files.createDirectories(repo.resolve(".git"));
    billingEntry =
        new ProjectSetup.Entry(
            "billing", repo.toString(), "origin/main", null, null, null, null, null);
    paths = configPaths().withRoot(confFolder).build();
    when(git.run(any(), any(), anyList())).thenReturn(new Processes.Result(0, "origin/main\n", ""));
    when(git.run(any(), any(), argThat(command -> command.contains("--show-toplevel"))))
        .thenReturn(new Processes.Result(0, repo + "\n", ""));
    doReturn(new Processes.Result(0, repo + "\n", ""))
        .when(bareGit)
        .run(any(), any(), argThat(command -> command.contains("--show-toplevel")));
    setup =
        new ProjectSetup(
            config,
            new ConfigWriter(config, paths),
            new RepositoryReading(config, git, _ -> List.of(), host),
            host);
    bareSetup =
        new ProjectSetup(
            config,
            new ConfigWriter(config, paths),
            new RepositoryReading(config, bareGit, _ -> List.of(), host),
            host);
  }

  @AfterEach
  void unlock() {
    confFolder.toFile().setWritable(true);
  }

  @Nested
  class Adding {
    @Test
    void addsTheEntryUnderProjectsAndKeepsEveryOtherLineAsItWas() throws Exception {
      Files.writeString(
          configFile,
          """
          # mine
          orchestrator:
            projects:
              web:
                path: /srv/web
                baseBranch: origin/main
            keepAwake: false   # stays
          """);
      String answer =
          setup.add(
              new ProjectSetup.Entry(
                  "billing",
                  repo.toString(),
                  "origin/main",
                  "dev",
                  List.of("./gradlew", "test"),
                  "the invoicing backend",
                  null,
                  null));

      assertThat(answer).isEqualTo("Added billing to jagt.yml");

      assertThat(Files.readString(configFile))
          .isEqualTo(
              """
              # mine
              orchestrator:
                projects:
                  billing:
                    path: "%s"
                    baseBranch: "origin/main"
                    deployBranch: "dev"
                    verifyCommand: ["./gradlew","test"]
                    about: "the invoicing backend"
                  web:
                    path: /srv/web
                    baseBranch: origin/main
                keepAwake: false   # stays
              """
                  .formatted(repo));
    }

    @Test
    void addsUnderTheOrchestratorsProjectsAtTheIndentItsEntriesUseAndNotUnderTheTrackers()
        throws Exception {
      Files.writeString(
          configFile,
          """
          orchestrator:   # mine
              tracker:
                  projects:
                      - ABC
              projects:
                  web:
                      path: /srv/web
                      baseBranch: origin/main
          """);

      setup.add(billingEntry);

      assertThat(Files.readString(configFile))
          .isEqualTo(
              """
              orchestrator:   # mine
                  tracker:
                      projects:
                          - ABC
                  projects:
                      billing:
                          path: "%s"
                          baseBranch: "origin/main"
                      web:
                          path: /srv/web
                          baseBranch: origin/main
              """
                  .formatted(repo));
    }

    @Test
    void addsTheFirstProjectToAnEmptyProjectsMap() throws Exception {
      Files.writeString(configFile, "orchestrator:\n  projects: {}\n  keepAwake: false\n");

      setup.add(billingEntry);

      assertThat(Files.readString(configFile))
          .isEqualTo(
              "orchestrator:\n  projects:\n    billing:\n      path: \"%s\"\n".formatted(repo)
                  + "      baseBranch: \"origin/main\"\n  keepAwake: false\n");
    }

    @Test
    void addsTheFirstProjectOfFreshInstallThatHasNoConfigFileYet() throws Exception {
      Files.delete(configFile);

      setup.add(billingEntry);

      assertThat(Files.readString(configFile))
          .isEqualTo(
              "orchestrator:\n  projects:\n    billing:\n      path: \"%s\"\n".formatted(repo)
                  + "      baseBranch: \"origin/main\"\n");
    }

    @Test
    void keepsConfigFileThatIsSymlinkAndWritesTheEntryIntoItsTarget() throws Exception {
      Path target = Files.writeString(root.resolve("real.yml"), "orchestrator:\n  projects: {}\n");
      Files.delete(configFile);
      Files.createSymbolicLink(configFile, target);

      setup.add(billingEntry);

      assertThat(Files.isSymbolicLink(configFile)).isTrue();
      assertThat(Files.readString(target)).contains("billing:");
    }

    @Test
    void addsRepositoryWithNoRemoteAndWritesRemoteNone() throws Exception {
      doReturn(new Processes.Result(0, "", ""))
          .when(bareGit)
          .run(any(), any(), argThat(command -> command.contains("remote") && command.size() == 4));
      doReturn(new Processes.Result(0, "main\n", ""))
          .when(bareGit)
          .run(any(), any(), argThat(command -> command.contains("main")));

      bareSetup.add(
          new ProjectSetup.Entry("billing", repo.toString(), "main", null, null, null, null, null));

      assertThat(Files.readString(configFile))
          .isEqualTo(
              """
              orchestrator:
                projects:
                  billing:
                    path: "%s"
                    baseBranch: "main"
                    remote: "none"
              """
                  .formatted(repo));
    }

    @Test
    void addsAtTheIndentTheExistingEntriesUseWhenItIsNotTwiceTheMapsOwn() throws Exception {
      Files.writeString(
          configFile,
          """
          orchestrator:
            projects:
               web:
                  path: /srv/web
                  baseBranch: origin/main
          """);

      setup.add(billingEntry);

      assertThat(Files.readString(configFile))
          .startsWith(
              """
              orchestrator:
                projects:
                   billing:
                      path: "%s"
              """
                  .formatted(repo));
    }
  }

  @Nested
  class AddRefused {
    @Test
    void refusesPathThatIsNotGitRepositoryAndWritesNothing() throws Exception {
      Path folder = Files.createDirectories(root.resolve("notes"));
      doReturn(new Processes.Result(128, "", "not a git repository"))
          .when(git)
          .run(any(), any(), anyList());
      assertThatThrownBy(() ->
              setup.add(
                  new ProjectSetup.Entry(
                      "notes", folder.toString(), "origin/main", null, null, null, null, null)))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessage("not a git repository");
      assertThat(Files.readString(configFile)).isEqualTo("orchestrator:\n  projects: {}\n");
    }

    @Test
    void refusesKeyAnotherProjectAlreadyHolds() throws Exception {
      Files.writeString(
          configFile,
          """
          orchestrator:
            projects:
              billing: {path: /srv/other, baseBranch: origin/main}
          """);
      assertThatThrownBy(() -> setup.add(billingEntry))
          .isInstanceOf(IllegalArgumentException.class);
      assertThat(Files.readString(configFile))
          .isEqualTo(
              """
              orchestrator:
                projects:
                  billing: {path: /srv/other, baseBranch: origin/main}
              """);
    }

    @Test
    void refusesDeployBranchEqualToTheBaseBranchAndLeavesTheFileUnchanged() throws Exception {
      assertThatThrownBy(() ->
              setup.add(
                  new ProjectSetup.Entry(
                      "billing", repo.toString(), "origin/main", "main", null, null, null, null)))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessageContaining("jagt never writes to the base branch");
      assertThat(Files.readString(configFile)).isEqualTo("orchestrator:\n  projects: {}\n");
    }

    @Test
    void putsTheFileBackWhenTheInsertedEntryDoesNotRead() throws Exception {
      ConfigService spied = spy(config);
      doThrow(new ConfigSource.Unreadable("bad yaml", null)).when(spied).project("billing");
      ProjectSetup spying =
          new ProjectSetup(
              spied,
              new ConfigWriter(spied, paths),
              new RepositoryReading(spied, git, _ -> List.of(), host),
              host);

      assertThatThrownBy(() -> spying.add(billingEntry))
          .isInstanceOfSatisfying(
              ConfigWriteFailed.class,
              failure -> assertThat(failure.reason()).isEqualTo(ConfigWriteFailed.Reason.RESTORED))
          .hasMessage("jagt.yml did not read after the change, so it was put back: bad yaml");
      assertThat(Files.readString(configFile)).isEqualTo("orchestrator:\n  projects: {}\n");
    }

    @Test
    void namesTheFileWhenItDidNotReadAndCouldNotBePutBack() throws Exception {
      ConfigService spied = spy(config);
      doAnswer(
              _ -> {
                Files.delete(configFile);
                Files.createDirectories(configFile.resolve("child"));
                throw new ConfigSource.Unreadable("bad yaml", null);
              })
          .when(spied)
          .project("billing");
      ProjectSetup stranded =
          new ProjectSetup(
              spied,
              new ConfigWriter(spied, paths),
              new RepositoryReading(spied, git, _ -> List.of(), host),
              host);

      assertThatThrownBy(() -> stranded.add(billingEntry))
          .isInstanceOfSatisfying(
              ConfigWriteFailed.class,
              failure ->
                  assertThat(failure.reason()).isEqualTo(ConfigWriteFailed.Reason.NOT_RESTORED))
          .hasMessageStartingWith(
              "jagt.yml did not read after the change and the last good file was not put back:");
    }

    @Test
    void refusesToAddWhereTheFileHoldsNoProjectsUnderOrchestrator() throws Exception {
      Files.writeString(configFile, "orchestrator:\n  keepAwake: false\n");
      assertThatThrownBy(() -> setup.add(billingEntry))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessage("jagt.yml holds no projects: under orchestrator: to add to");
    }

    @Test
    void refusesRepositoryByTheFirstThingThatIsWrongWithItNotByWhatIsFine() throws Exception {
      doReturn(new Processes.Result(0, "git@host.test:g/p.git\n", ""))
          .when(bareGit)
          .run(any(), any(), argThat(command -> command.contains("get-url")));
      assertThatThrownBy(() -> bareSetup.add(billingEntry))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessage("no origin/main or origin/master to cut tasks from");
    }

    @Test
    void addFailsAsTypedWriteFailureAndLeavesTheFileUnchangedWhereItsFolderCannotBeWritten()
        throws Exception {
      String before =
          """
          orchestrator:
            projects:
              web:
                path: /srv/web
                baseBranch: origin/main
          """;
      Files.writeString(configFile, before);
      confFolder.toFile().setWritable(false);

      assertThatThrownBy(() -> setup.add(billingEntry)).isInstanceOf(ConfigWriteFailed.class);
      assertThat(Files.readString(configFile)).isEqualTo(before);
    }

    @Test
    void addFailsAsTypedWriteFailureAndLeavesTheFileUnchangedWhereJagtYmlIsReadOnly()
        throws Exception {
      String before =
          """
          orchestrator:
            projects:
              web:
                path: /srv/web
                baseBranch: origin/main
          """;
      Files.writeString(configFile, before);
      configFile.toFile().setWritable(false);

      assertThatThrownBy(() -> setup.add(billingEntry)).isInstanceOf(ConfigWriteFailed.class);
      assertThat(Files.readString(configFile)).isEqualTo(before);
    }
  }

  @Nested
  class Change {
    @Test
    void editRewritesTheManagedKeysOfOneBlockAndKeepsItsOtherKeysAndEveryOtherLine()
        throws Exception {
      Files.writeString(
          configFile,
          """
          # mine
          orchestrator:
            projects:
              billing:
                # why
                path: /old/path
                baseBranch: origin/main
                codeHost: github
                verifyCommand:
                  - ./gradlew
                  - test
              web:
                path: /srv/web
                baseBranch: origin/main
            keepAwake: false   # stays
          """);
      String answer =
          setup.edit(
              new ProjectSetup.Entry(
                  "billing",
                  repo.toString(),
                  "origin/main",
                  "dev",
                  List.of("make", "test"),
                  "the invoicing backend",
                  null,
                  null));

      assertThat(answer).isEqualTo("Changed billing in jagt.yml");
      assertThat(Files.readString(configFile))
          .isEqualTo(
              """
              # mine
              orchestrator:
                projects:
                  billing:
                    path: "%s"
                    baseBranch: "origin/main"
                    deployBranch: "dev"
                    verifyCommand: ["make","test"]
                    about: "the invoicing backend"
                    # why
                    codeHost: github
                  web:
                    path: /srv/web
                    baseBranch: origin/main
                keepAwake: false   # stays
              """
                  .formatted(repo));
    }

    @Test
    void editKeepsTheProjectsOwnPathWhereItIsUnchanged() throws Exception {
      Files.writeString(
          configFile,
          "orchestrator:\n  projects:\n    billing:\n      path: \""
              + repo
              + "\"\n      baseBranch: origin/main\n");
      String answer =
          setup.edit(
              new ProjectSetup.Entry(
                  "billing",
                  repo.toString(),
                  "origin/main",
                  null,
                  null,
                  "now with a line",
                  null,
                  null));

      assertThat(answer).isEqualTo("Changed billing in jagt.yml");
    }

    @Test
    void editRefusesPathAnotherProjectAlreadyHoldsAndLeavesTheFileUnchanged() throws Exception {
      String before =
          "orchestrator:\n"
              + "  projects:\n"
              + "    billing:\n"
              + "      path: /srv/billing\n"
              + "      baseBranch: origin/main\n"
              + "    web:\n"
              + "      path: \""
              + repo
              + "\"\n      baseBranch: origin/main\n";
      Files.writeString(configFile, before);
      assertThatThrownBy(() -> setup.edit(billingEntry))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessage("a project already points here");
      assertThat(Files.readString(configFile)).isEqualTo(before);
    }

    @Test
    void editRefusesProjectTheFileDoesNotHold() throws Exception {
      Files.writeString(
          configFile,
          """
          orchestrator:
            projects:
              web:
                path: /srv/web
                baseBranch: origin/main
          """);
      assertThatThrownBy(() -> setup.edit(billingEntry))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessageContaining("No project billing");
    }

    @Test
    void editRewritesEntryWrittenInlineAsBlock() throws Exception {
      Files.writeString(
          configFile,
          """
          orchestrator:
            projects:
              billing: {path: /srv/billing, baseBranch: origin/main}
          """);

      setup.edit(billingEntry);

      assertThat(Files.readString(configFile))
          .isEqualTo(
              "orchestrator:\n  projects:\n    billing:\n      path: \""
                  + repo
                  + "\"\n      baseBranch: \"origin/main\"\n");
    }

    @Test
    void removeDeletesOneBlockAndLeavesTheCommentOfTheNextOne() throws Exception {
      Files.writeString(
          configFile,
          """
          orchestrator:
            projects:
              billing:
                path: /srv/billing
                baseBranch: origin/main
                labels: [BILL]

              # the web one
              web:
                path: /srv/web
                baseBranch: origin/main
            keepAwake: false   # stays
          """);
      String answer = setup.remove("billing");

      assertThat(answer).isEqualTo("Removed billing from jagt.yml");
      assertThat(Files.readString(configFile))
          .isEqualTo(
              """
              orchestrator:
                projects:

                  # the web one
                  web:
                    path: /srv/web
                    baseBranch: origin/main
                keepAwake: false   # stays
              """);
    }

    @Test
    void removeDeletesTheLastBlockOfTheFileWhereTheSectionEndsTheFile() throws Exception {
      Files.writeString(
          configFile,
          """
          orchestrator:
            projects:
              web:
                path: /srv/web
                baseBranch: origin/main
              billing:
                path: /srv/billing
                baseBranch: origin/main
          """);
      setup.remove("billing");

      assertThat(Files.readString(configFile))
          .isEqualTo(
              """
              orchestrator:
                projects:
                  web:
                    path: /srv/web
                    baseBranch: origin/main
              """);
    }

    @Test
    void removeRefusesTheOnlyProjectBecauseJagtDoesNotStartWithoutOne() throws Exception {
      String before =
          """
          orchestrator:
            projects:
              billing:
                path: /srv/billing
                baseBranch: origin/main
          """;
      Files.writeString(configFile, before);
      assertThatThrownBy(() -> setup.remove("billing"))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessageContaining("only project");
      assertThat(Files.readString(configFile)).isEqualTo(before);
    }

    @Test
    void entryServesOneProjectsManagedKeysAndRefusesKeyJagtYmlDoesNotHold() throws Exception {
      Files.writeString(
          configFile,
          """
          orchestrator:
            projects:
              billing:
                path: /srv/billing
                baseBranch: origin/main
                deployBranch: dev
                about: the invoicing backend
                labels: [bill, pay]
                humanPaths: ["**/auth/**"]
          """);
      assertThat(setup.entry("billing"))
          .isEqualTo(
              new ProjectSetup.Entry(
                  "billing",
                  "/srv/billing",
                  "origin/main",
                  "dev",
                  List.of(),
                  "the invoicing backend",
                  List.of("bill", "pay"),
                  List.of("**/auth/**")));
      assertThatThrownBy(() -> setup.entry("web")).isInstanceOf(IllegalArgumentException.class);
    }
  }
}
