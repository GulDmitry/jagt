package dev.jagt.orchestrator.stand;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class FakeGlabTest {

  private final FakeGlab glab = new FakeGlab();

  @Test
  void listsNoFailedJobOfTheParentPipelineSoTheFailureSitsInItsBridge() {
    String printed =
        glab.run(
            List.of(
                "api",
                "--hostname",
                "stand.example",
                "projects/stand%2Fproj/pipelines/10/jobs?scope[]=failed&per_page=100"));

    assertThat(printed).isEqualTo("[]");
  }

  @Test
  void failsOneTriggerBridgeWhoseChildPipelineIsOnAnotherProject() {
    String printed =
        glab.run(
            List.of(
                "api",
                "--hostname",
                "stand.example",
                "projects/stand%2Fproj/pipelines/10/bridges?per_page=100"));

    assertThat(printed)
        .contains("\"status\":\"failed\"")
        .contains("\"id\":11")
        .contains("\"project_id\":77");
  }

  @Test
  void listsTheChildsFailedScriptJob() {
    String printed =
        glab.run(
            List.of(
                "api",
                "--hostname",
                "stand.example",
                "projects/77/pipelines/11/jobs?scope[]=failed&per_page=100"));

    assertThat(printed)
        .contains("\"name\":\"child-unit-tests\"")
        .contains("\"failure_reason\":\"script_failure\"");
  }

  @Test
  void holdsOneOpenResolvableThreadAwaitingTheAgent() {
    String printed =
        glab.run(
            List.of(
                "api",
                "--hostname",
                "stand.example",
                "projects/stand%2Fproj/merge_requests/1/discussions?per_page=100&page=1"));

    assertThat(printed)
        .contains("rename the helper")
        .contains("\"resolvable\":true")
        .contains("\"resolved\":false");
  }

  @Test
  void refusesWriteBecauseStandHostChangesNothing() {
    List<String> post =
        List.of("api", "--hostname", "stand.example", "-X", "POST", "projects/p/merge_requests");

    assertThatThrownBy(() -> glab.run(post))
        .isInstanceOf(StandFailure.class)
        .hasMessageContaining("does not answer");
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "user|jagt-stand",
        "projects/p/merge_requests?state=opened&per_page=1&source_branch=b|merge_requests/1",
        "projects/p/merge_requests/1|\"state\":\"opened\"",
        "projects/p/merge_requests/1/approvals|{}",
        "projects/p/pipelines?sha=abc&per_page=1|\"status\":\"failed\"",
        "projects/77/jobs/501/trace|FAILED test_loan_fine"
      })
  void answersTheReadsTheRoundMakes(String endpoint, String expected) {
    String printed = glab.run(List.of("api", "--hostname", "stand.example", endpoint));

    assertThat(printed).contains(expected);
  }

  @Test
  void answersAuthStatusAsSignedIn() {
    assertThat(glab.run(List.of("auth", "status"))).contains("Logged in");
  }

  @Test
  void refusesReadItDoesNotServe() {
    List<String> unknown = List.of("api", "--hostname", "stand.example", "projects/p/branches");

    assertThatThrownBy(() -> glab.run(unknown)).isInstanceOf(StandFailure.class);
  }
}
