package dev.jagt.orchestrator.job.refine;

import dev.jagt.orchestrator.job.refine.RefineSettings.Settings;
import dev.jagt.orchestrator.job.refine.RefineSettings.Threshold;
import dev.jagt.orchestrator.job.refine.change.Replay;
import java.util.List;
import java.util.Map;

public record TestRefineSettingsBuilder(
    String project, Replay replay, Map<String, List<String>> homes) {

  public static TestRefineSettingsBuilder refineSettings() {
    return new TestRefineSettingsBuilder("", new Replay(List.of(), 30), Map.of());
  }

  public TestRefineSettingsBuilder withProject(String project) {
    return new TestRefineSettingsBuilder(project, replay, homes);
  }

  public TestRefineSettingsBuilder withReplay(Replay replay) {
    return new TestRefineSettingsBuilder(project, replay, homes);
  }

  public TestRefineSettingsBuilder withHomes(Map<String, List<String>> homes) {
    return new TestRefineSettingsBuilder(project, replay, homes);
  }

  public Settings build() {
    return new Settings(true, project, 24, new Threshold(3, 30), 3, 180, homes, replay);
  }
}
