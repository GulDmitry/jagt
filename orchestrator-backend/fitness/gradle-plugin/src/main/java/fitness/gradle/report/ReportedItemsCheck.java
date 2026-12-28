package fitness.gradle.report;

import fitness.core.Measurement;
import fitness.gradle.check.FitnessFunctionCheck;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.tasks.InputFile;
import org.gradle.api.tasks.PathSensitive;
import org.gradle.api.tasks.PathSensitivity;

/** A function whose items are the lines of a report another task writes. */
public abstract class ReportedItemsCheck extends FitnessFunctionCheck {

  @InputFile
  @PathSensitive(PathSensitivity.NONE)
  public abstract RegularFileProperty getReport();

  @Override
  protected Measurement measure() {
    try {
      return Measurement.of(Files.readAllLines(getReport().get().getAsFile().toPath()));
    } catch (IOException e) {
      throw new UncheckedIOException("cannot read " + getReport().get(), e);
    }
  }
}
