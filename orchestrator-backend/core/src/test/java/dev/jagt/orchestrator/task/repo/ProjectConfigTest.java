package dev.jagt.orchestrator.task.repo;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class ProjectConfigTest {

  @Nested
  class RouterAndPaths {
    @Test
    void tellsRouterWhatTheRepositoryIsInTheWordsTheInstallWrote() {
      var project =
          new ProjectConfig(
              new ProjectConfig.Repository(
                  "/repos/parser",
                  List.of(),
                  "the PDF parser behind the intake form",
                  List.of(),
                  List.of(),
                  null,
                  null,
                  null),
              new ProjectConfig.Branches("origin/main", "release", null, Map.of()),
              ProjectConfig.CodeHost.defaults(),
              new ProjectConfig.Verify(List.of(), null, List.of()),
              ProjectConfig.Setup.NONE);

      assertThat(project.aboutOrPath()).isEqualTo("the PDF parser behind the intake form");
    }

    @Test
    void fallsBackToThePathWhereNobodyWroteOne() {
      var project = new ProjectConfig("/repos/parser", "origin/main", "dev", List.of());

      assertThat(project.aboutOrPath()).isEqualTo("/repos/parser");
    }

    @Test
    void listsTheHumanPathsTheInstallWroteAndNoneWhereItWroteNone() {
      var declared =
          new ProjectConfig(
              new ProjectConfig.Repository(
                  "/repos/parser",
                  List.of(),
                  null,
                  List.of("db/migration/**"),
                  List.of(),
                  null,
                  null,
                  null),
              new ProjectConfig.Branches("main", "dev", null, Map.of()),
              ProjectConfig.CodeHost.defaults(),
              new ProjectConfig.Verify(List.of(), null, List.of()),
              ProjectConfig.Setup.NONE);
      var undeclared = new ProjectConfig("/repos/parser", "main", "dev", List.of());

      assertThat(declared.humanPaths()).containsExactly("db/migration/**");
      assertThat(undeclared.humanPaths()).isEmpty();
    }
  }

  @Nested
  class BaseAndDeployBranch {
    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
          "main        | refs/heads/main",
          "origin/main | refs/heads/main",
          "main        | origin/main",
          "main        | refs/remotes/origin/main",
          "main        | +refs/heads/main",
          "main        | ' main '",
          "refs/heads/main | main"
        })
    void deploysIntoTheBaseBranchWhenBothNameItInAnotherSpelling(String base, String deploy) {
      var project = new ProjectConfig("/repos/parser", base, deploy, List.of());

      assertThat(project.deploysIntoTheBaseBranch()).isTrue();
    }

    @ParameterizedTest
    @CsvSource({"main,dev", "main,''", "'',main", "origin/main,origin/dev"})
    void doesNotDeployIntoTheBaseBranchWhenTheDeployBranchIsAnotherOrBlank(
        String base, String deploy) {
      var project = new ProjectConfig("/repos/parser", base, deploy, List.of());

      assertThat(project.deploysIntoTheBaseBranch()).isFalse();
    }

    @Test
    void writesTheBaseBranchAsLocalName() {
      var project = new ProjectConfig("/repos/parser", "origin/main", "dev", List.of());

      assertThat(project.baseBranchName()).isEqualTo("main");
    }

    @Test
    void readsTheBaseBranchWithoutTheProjectsOwnRemotePrefix() {
      var project =
          new ProjectConfig(
              new ProjectConfig.Repository(
                  "/repos/parser", List.of(), null, List.of(), List.of(), null, null, null),
              new ProjectConfig.Branches("upstream/main", "dev", "upstream", Map.of()),
              ProjectConfig.CodeHost.defaults(),
              new ProjectConfig.Verify(List.of(), null, List.of()),
              ProjectConfig.Setup.NONE);

      assertThat(project.baseBranchName()).isEqualTo("main");
    }

    @Test
    void refusesToDeployIntoTheBaseBranchWhereTheRepositoryHasNoRemote() {
      var project =
          new ProjectConfig(
              new ProjectConfig.Repository(
                  "/repos/parser", List.of(), null, List.of(), List.of(), null, null, null),
              new ProjectConfig.Branches("main", "main", "none", Map.of()),
              ProjectConfig.CodeHost.defaults(),
              new ProjectConfig.Verify(List.of(), null, List.of()),
              ProjectConfig.Setup.NONE);

      assertThat(project.deploysIntoTheBaseBranch()).isTrue();
    }
  }

  @Nested
  class ProjectEntryFlatKeys {
    @ParameterizedTest
    @CsvSource({"0", "-3"})
    void limitsVerifyCommandToTwentyMinutesWhereTheWrittenMinutesAreNotPositive(int written) {
      var project =
          new ProjectConfig(
              new ProjectConfig.Repository(
                  "/repos/parser", List.of(), null, List.of(), List.of(), null, null, null),
              new ProjectConfig.Branches("main", "dev", null, Map.of()),
              ProjectConfig.CodeHost.defaults(),
              new ProjectConfig.Verify(List.of(), written, List.of()),
              ProjectConfig.Setup.NONE);

      assertThat(project.verifyTimeoutOrDefault()).isEqualTo(Duration.ofMinutes(20));
    }

    @Test
    void readsTheRequiredChecksWrittenAndDropsBlankOnes() {
      String written =
          """
          {"path":"/repos/parser","baseBranch":"main","requiredChecks":["e2e"," ","lint"]}\
          """;

      ProjectConfig project = JsonMapper.builder().build().readValue(written, ProjectConfig.class);

      assertThat(project.requiredChecks()).containsExactly("e2e", "lint");
    }

    @Test
    void approvesNoDesignWhereTheWrittenPatternIsBlank() {
      String written =
          """
          {"path":"/repos/parser","baseBranch":"main","approvedDesign":" "}\
          """;

      ProjectConfig project = JsonMapper.builder().build().readValue(written, ProjectConfig.class);

      assertThat(project.approvesDesignOf(List.of("design-ok"))).isFalse();
    }

    @Test
    void requiresNoCheckWhereNoneIsWritten() {
      String written =
          """
          {"path":"/repos/parser","baseBranch":"main"}\
          """;

      ProjectConfig project = JsonMapper.builder().build().readValue(written, ProjectConfig.class);

      assertThat(project.requiredChecks()).isEmpty();
    }

    @Test
    void readsAndWritesTheFlatKeysOfProjectEntry() {
      String written =
          """
          {"path":"/repos/parser","baseBranch":"upstream/main","deployBranch":"dev","labels":["pdf"],
           "verifyCommand":["make","check"],"about":"the parser","humanPaths":["db/**"],
           "codeHost":"gitlab","codeHostName":"main","codeHostMcpServer":"acme gitlab","pipelineCommand":["p"],"retryCommand":["r"],
           "loginCommand":["l"],"remote":"upstream","closeCommand":["c"],"notesCommand":["n"],"verifyMinutes":7,
           "awaitingCommand":["a"],"changeCommand":["ch"],"postCommand":["po"],"reviewBots":["bot"],
           "requestLabels":{"opened":["jagt"],"stopped.ships":["stuck"]}}\
          """;
      JsonMapper mapper = JsonMapper.builder().build();

      ProjectConfig project = mapper.readValue(written, ProjectConfig.class);

      assertThat(project.host().writes().requestLabels().on("opened")).containsExactly("jagt");

      assertThat(project.path()).isEqualTo("/repos/parser");
      assertThat(project.verifyMinutes()).isEqualTo(7);
      assertThat(project.codeHostMcpServer()).isEqualTo("acme gitlab");
      assertThat(project.host().review().postCommand()).containsExactly("po");
      assertThat(mapper.<JsonNode>valueToTree(project)).isEqualTo(mapper.readTree(written));
    }

    @Test
    @Tag("scenario:platform/a-teardown-command")
    void readsAndWritesTheSetupInstallAndTeardownKeysOfProjectEntry() {
      String written =
          """
          {"path":"/repos/parser","baseBranch":"main","setupCommand":["s"],"setupMinutes":3,
           "installCommand":["i"],"installFolders":["deps"],"teardownCommand":["down","-v"]}\
          """;
      JsonMapper mapper = JsonMapper.builder().build();

      ProjectConfig project = mapper.readValue(written, ProjectConfig.class);

      assertThat(project.setup().teardownCommand()).containsExactly("down", "-v");
      assertThat(project.installCommand()).containsExactly("i");
      assertThat(project.installFolders()).containsExactly("deps");
      assertThat(mapper.<JsonNode>valueToTree(project)).isEqualTo(mapper.readTree(written));
    }

    @Test
    void readsAndWritesTheShipKeyOfProjectEntry() {
      String written =
          """
          {"path":"/repos/parser","baseBranch":"main","ship":{"by":"jagt","template":".jagt/request.md"}}\
          """;
      JsonMapper mapper = JsonMapper.builder().build();

      ProjectConfig project = mapper.readValue(written, ProjectConfig.class);

      assertThat(project.branches().shipsByJagt()).isTrue();
      assertThat(project.branches().shipTemplate()).isEqualTo(".jagt/request.md");
      assertThat(mapper.<JsonNode>valueToTree(project).path("ship"))
          .isEqualTo(mapper.readTree(written).path("ship"));
    }

    @Test
    void leavesShippingToTheSessionWhereTheShipKeySaysSession() {
      String written =
          """
          {"path":"/repos/parser","baseBranch":"main","ship":{"by":"session"}}\
          """;

      ProjectConfig project = JsonMapper.builder().build().readValue(written, ProjectConfig.class);

      assertThat(project.branches().shipsByJagt()).isFalse();
    }

    @Test
    void credentialCheckWithNoCommandOrRenewalReadsEmpty() {
      var check =
          JsonMapper.builder()
              .build()
              .readValue("{\"name\": \"registry\"}", ProjectConfig.CredentialCheck.class);

      assertThat(check.command()).isEmpty();
      assertThat(check.renewedBy()).isEmpty();
    }

    @Test
    void projectDeclaringNoCredentialChecksHasNone() {
      var project = new ProjectConfig("/repos/parser", "origin/main", "dev", List.of());

      assertThat(project.credentialChecks()).isEmpty();
    }
  }

  @Nested
  class DeclaredChecksAndHostName {
    @Test
    void projectEntryNamesTheCredentialChecksItDeclares() {
      String written =
          """
          {"path":"/repos/parser","baseBranch":"main","credentialChecks":[{"name":"registry","command":["login","--check"],"renewedBy":"run login"}]}\
          """;

      ProjectConfig project = JsonMapper.builder().build().readValue(written, ProjectConfig.class);

      assertThat(project.credentialChecks())
          .extracting(ProjectConfig.CredentialCheck::name)
          .containsExactly("registry");
    }

    @Test
    void codeHostTakesItsNameFromTheEntry() {
      String written =
          """
          {"path":"/repos/parser","baseBranch":"main","codeHost":"gitlab","codeHostName":"main"}\
          """;

      ProjectConfig project = JsonMapper.builder().build().readValue(written, ProjectConfig.class);

      assertThat(project.host().name()).isEqualTo("main");
    }
  }

  @Nested
  class MarkersAndReproduction {
    @Test
    void mapsTheFirstTicketLabelNamingMarkerToItsBase() {
      String written =
          """
          {"path":"/repos/parser","baseBranch":"main","baseByMarker":{"hotfix":"origin/production","urgent":"origin/urgent"}}\
          """;
      ProjectConfig project = JsonMapper.builder().build().readValue(written, ProjectConfig.class);

      assertThat(project.baseByMarkerOf(List.of("backend", "urgent", "hotfix")))
          .isEqualTo("origin/urgent");
    }

    @ParameterizedTest
    @CsvSource({"true,true", "false,false"})
    @Tag("scenario:protocol/a-project-that-reproduces")
    void reproducesExactlyWhereTheProjectWritesReproduceOn(String written, boolean reproduces) {
      String entry =
          "{\"path\":\"/repos/parser\",\"baseBranch\":\"main\",\"reproduce\":" + written + "}";

      ProjectConfig project = JsonMapper.builder().build().readValue(entry, ProjectConfig.class);

      assertThat(project.setup().reproduces()).isEqualTo(reproduces);
    }

    @Test
    @Tag("scenario:protocol/a-project-that-does-not-reproduce")
    void reproducesNothingWhereTheProjectWritesNoReproduceAndWritesNoneBack() {
      JsonMapper mapper = JsonMapper.builder().build();
      String entry = "{\"path\":\"/repos/parser\",\"baseBranch\":\"main\"}";
      ProjectConfig project = mapper.readValue(entry, ProjectConfig.class);

      assertThat(project.setup().reproduces()).isFalse();
      assertThat(mapper.<JsonNode>valueToTree(project).has("reproduce")).isFalse();
    }

    @Test
    void mapsNoBaseWhereNoTicketLabelNamesMarker() {
      String written =
          """
          {"path":"/repos/parser","baseBranch":"main","baseByMarker":{"hotfix":"origin/production"}}\
          """;
      ProjectConfig project = JsonMapper.builder().build().readValue(written, ProjectConfig.class);

      assertThat(project.baseByMarkerOf(List.of("backend"))).isNull();
      assertThat(
              new ProjectConfig("/repos/parser", "main", "dev", List.of())
                  .baseByMarkerOf(List.of("hotfix")))
          .isNull();
    }
  }
}
