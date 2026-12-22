package dev.jagt.orchestrator.eval;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.regex.Pattern;

/**
 * The files a fresh clone holds, as the working tree has them now, without the cases that name the
 * answers.
 */
public record DocsClone(Path root) implements AutoCloseable {

  private static final String CASES = "docs/eval/";

  public static DocsClone of(Path repository) {
    try {
      return copyOf(repository);
    } catch (IOException failure) {
      throw new UncheckedIOException("cannot clone " + repository, failure);
    } catch (InterruptedException interrupted) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException("cloning interrupted: " + repository, interrupted);
    }
  }

  private static DocsClone copyOf(Path repository) throws IOException, InterruptedException {
    Path root = Files.createTempDirectory("docs-clone-").toRealPath();
    Process listing =
        new ProcessBuilder("git", "-C", repository.toString(), "ls-files", "-z", "--cached")
            .redirectError(ProcessBuilder.Redirect.DISCARD)
            .start();
    String tracked = new String(listing.getInputStream().readAllBytes(), UTF_8);
    if (listing.waitFor() != 0) {
      throw new IllegalStateException("git ls-files failed in " + repository);
    }
    List<String> files =
        Pattern.compile("\0")
            .splitAsStream(tracked)
            .filter(file -> !file.isEmpty() && !file.startsWith(CASES))
            .toList();
    for (String file : files) {
      Path from = repository.resolve(file);
      if (Files.exists(from, LinkOption.NOFOLLOW_LINKS)) {
        Path to = root.resolve(file);
        Files.createDirectories(to.getParent());
        Files.copy(from, to, LinkOption.NOFOLLOW_LINKS, StandardCopyOption.COPY_ATTRIBUTES);
      }
    }
    return new DocsClone(root);
  }

  @Override
  public void close() throws IOException {
    EvalFiles.deleteAll(root);
  }
}
