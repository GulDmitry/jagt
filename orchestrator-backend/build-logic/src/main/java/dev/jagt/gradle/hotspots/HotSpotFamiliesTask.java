package dev.jagt.gradle.hotspots;

import dev.jagt.gradle.exec.Git;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import org.gradle.api.DefaultTask;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.tasks.Internal;
import org.gradle.api.tasks.OutputFile;
import org.gradle.api.tasks.TaskAction;
import org.gradle.work.DisableCachingByDefault;

/** Writes the defect families of the class the last 30 days of fixes span the most of. */
@DisableCachingByDefault(because = "it reads git history as it is now")
public abstract class HotSpotFamiliesTask extends DefaultTask {

  @Internal
  public abstract DirectoryProperty getRepository();

  @OutputFile
  public abstract RegularFileProperty getReport();

  @TaskAction
  void write() {
    Path root = getRepository().get().getAsFile().toPath().getParent();
    List<String> lines =
        new HotSpots(root, new Git(root), Clock.systemUTC().instant())
            .topByFamilies().stream().limit(1).flatMap(HotSpots.Spot::familyLines).toList();
    Path report = getReport().get().getAsFile().toPath();
    try {
      Files.createDirectories(report.getParent());
      Files.write(report, lines);
    } catch (IOException e) {
      throw new UncheckedIOException("cannot write " + report, e);
    }
  }
}
