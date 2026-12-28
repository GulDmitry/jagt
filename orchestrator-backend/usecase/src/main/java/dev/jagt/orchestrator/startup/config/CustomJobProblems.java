package dev.jagt.orchestrator.startup.config;

import dev.jagt.orchestrator.config.outside.CustomJobConfig;
import dev.jagt.orchestrator.config.outside.JobsConfig;
import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.service.ConfigFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.scheduling.support.CronExpression;

/** What the custom jobs of a loaded config file say wrong of themselves, read from its values. */
public final class CustomJobProblems {

  private CustomJobProblems() {}

  /**
   * Each custom job must name itself once, hold a cron Spring reads and a prompt file that exists.
   */
  public static List<Problem> of(ConfigFile config, Path configFile) {
    List<CustomJobConfig> jobs = jobsOf(config).customOrNone();
    List<Problem> problems = new ArrayList<>();
    Set<String> seen = new HashSet<>();
    for (int index = 0; index < jobs.size(); index++) {
      CustomJobConfig job = jobs.get(index);
      String key = "orchestrator.jobs.custom[" + index + "]";
      problems.addAll(idProblems(job, key, seen));
      if (!CronExpression.isValidExpression(job.cronOrBlank())) {
        problems.add(refused(key + ".cron", job.cronOrBlank(), "not a Spring cron expression"));
      }
      if (!promptExists(configFile, job.promptOrBlank())) {
        problems.add(refused(key + ".prompt", job.promptOrBlank(), "not a file beside jagt.yml"));
      }
    }
    return problems;
  }

  private static JobsConfig jobsOf(ConfigFile config) {
    JobsConfig written = config.outside().jobs();
    return written == null ? JobsConfig.defaults() : written;
  }

  private static List<Problem> idProblems(CustomJobConfig job, String key, Set<String> seen) {
    if (job.idOrBlank().isEmpty()) {
      return List.of(refused(key + ".id", "", "blank"));
    }
    return seen.add(job.idOrBlank())
        ? List.of()
        : List.of(refused(key + ".id", job.idOrBlank(), "already the id of another custom job"));
  }

  private static boolean promptExists(Path configFile, String prompt) {
    return !prompt.isEmpty()
        && prompt.indexOf('\0') < 0
        && Files.isRegularFile(configFile.resolveSibling(prompt));
  }

  private static Problem refused(String key, String value, String why) {
    return new Problem(key, key + " is '" + value + "': " + why + ". Fix it, or remove the job.");
  }
}
