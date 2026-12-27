package dev.jagt.orchestrator.startup.config;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.host.Problem;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfigCheckCustomJobsTest {

  @TempDir private Path root;
  private ConfigCheckWorldModel world;

  @BeforeEach
  void checkOverTheTempRoot() throws Exception {
    world = new ConfigCheckWorldModel(root);
    Files.writeString(root.resolve("sweep.md"), "Sweep the tracker.");
  }

  @Test
  @Tag("scenario:unattended-work/a-custom-job-entry-is-right")
  void startsWhereEveryEntryHasItsIdItsCronAndItsPromptFile() throws Exception {
    Files.writeString(
        root.resolve("jagt.yml"),
        """
        orchestrator:
          jobs:
            custom:
              - { id: sweep, cron: "0 0 7 * * MON-FRI", prompt: sweep.md, tools: [jira_search] }
              - { id: late, cron: "0 0 18 * * *", prompt: sweep.md }
        """);

    assertThat(world.check().problems()).isEmpty();
  }

  @Test
  @Tag("scenario:unattended-work/a-custom-job-entry-is-wrong")
  void refusesBlankIdNamingItsKey() throws Exception {
    Files.writeString(
        root.resolve("jagt.yml"),
        """
        orchestrator:
          jobs:
            custom:
              - { cron: "0 0 7 * * *", prompt: sweep.md }
        """);

    assertThat(world.check().problems())
        .containsExactly(
            new Problem(
                "orchestrator.jobs.custom[0].id",
                "orchestrator.jobs.custom[0].id is '': blank. Fix it, or remove the job."));
  }

  @Test
  @Tag("scenario:unattended-work/a-custom-job-entry-is-wrong")
  void refusesRepeatedIdOnTheSecondEntry() throws Exception {
    Files.writeString(
        root.resolve("jagt.yml"),
        """
        orchestrator:
          jobs:
            custom:
              - { id: sweep, cron: "0 0 7 * * *", prompt: sweep.md }
              - { id: sweep, cron: "0 0 8 * * *", prompt: sweep.md }
        """);

    assertThat(world.check().problems())
        .containsExactly(
            new Problem(
                "orchestrator.jobs.custom[1].id",
                "orchestrator.jobs.custom[1].id is 'sweep': already the id of another custom job."
                    + " Fix it, or remove the job."));
  }

  @Test
  @Tag("scenario:unattended-work/a-custom-job-entry-is-wrong")
  void refusesCronSpringCannotParse() throws Exception {
    Files.writeString(
        root.resolve("jagt.yml"),
        """
        orchestrator:
          jobs:
            custom:
              - { id: sweep, cron: "every day", prompt: sweep.md }
        """);

    assertThat(world.check().problems())
        .containsExactly(
            new Problem(
                "orchestrator.jobs.custom[0].cron",
                "orchestrator.jobs.custom[0].cron is 'every day': not a Spring cron expression."
                    + " Fix it, or remove the job."));
  }

  @Test
  @Tag("scenario:unattended-work/a-custom-job-entry-is-wrong")
  void refusesPromptThatStartsWithNulCharacter() throws Exception {
    Files.writeString(
        root.resolve("jagt.yml"),
        """
        orchestrator:
          jobs:
            custom:
              - { id: sweep, cron: "0 0 7 * * *", prompt: "\\0sweep.md" }
        """);

    assertThat(world.check().problems())
        .containsExactly(
            new Problem(
                "orchestrator.jobs.custom[0].prompt",
                "orchestrator.jobs.custom[0].prompt is '\0sweep.md': not a file beside jagt.yml."
                    + " Fix it, or remove the job."));
  }

  @Test
  @Tag("scenario:unattended-work/a-custom-job-entry-is-wrong")
  void refusesPromptThatIsNoFileBesideTheConfig() throws Exception {
    Files.writeString(
        root.resolve("jagt.yml"),
        """
        orchestrator:
          jobs:
            custom:
              - { id: sweep, cron: "0 0 7 * * *", prompt: gone.md }
        """);

    assertThat(world.check().problems())
        .containsExactly(
            new Problem(
                "orchestrator.jobs.custom[0].prompt",
                "orchestrator.jobs.custom[0].prompt is 'gone.md': not a file beside jagt.yml."
                    + " Fix it, or remove the job."));
  }
}
