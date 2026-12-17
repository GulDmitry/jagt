package fitness.gradle;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.provider.ValueSource;
import org.gradle.api.provider.ValueSourceParameters;

/** Every file of the repository holding the directory that git tracks and the disk still has. */
public abstract class TrackedFiles implements ValueSource<List<File>, TrackedFiles.Parameters> {

  @Override
  public List<File> obtain() {
    Path directory = getParameters().getDirectory().get().getAsFile().toPath();
    Listing listing = lsFiles(directory);
    if (listing.exit() != 0) {
      throw new ToolFailureException("git", listing.exit(), listing.output().strip());
    }
    return Arrays.stream(listing.output().split("\0"))
        .filter(name -> !name.isEmpty())
        .map(name -> directory.resolve(name).normalize())
        .filter(Files::isRegularFile)
        .map(Path::toFile)
        .toList();
  }

  private static Listing lsFiles(Path directory) {
    try {
      Process process =
          new ProcessBuilder("git", "-C", directory.toString(), "ls-files", "-z", ":/")
              .redirectErrorStream(true)
              .start();
      String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
      return new Listing(process.waitFor(), output);
    } catch (IOException e) {
      throw new IllegalStateException("git did not start in " + directory, e);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException("interrupted running git in " + directory, e);
    }
  }

  private record Listing(int exit, String output) {}

  /** The directory inside the repository. */
  @FunctionalInterface
  public interface Parameters extends ValueSourceParameters {
    DirectoryProperty getDirectory();
  }
}
