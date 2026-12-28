package dev.jagt.gradle.testsfor;

import dev.jagt.gradle.exec.Git;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.Stream;

final class Repo {

  private static final long SCAN_LIMIT_BYTES = 1L << 20;

  private final Git git;
  private final Path top;
  private final Texts texts;
  private final Map<List<String>, List<String>> listings = new HashMap<>();

  private Repo(Git git, Path top) {
    this.git = git;
    this.top = top;
    this.texts = new Texts(top);
  }

  static Repo around(Path directory) {
    List<String> top = new Git(directory).lines("rev-parse", "--show-toplevel");
    if (top.isEmpty()) {
      throw new IllegalStateException("not inside a git repository: " + directory);
    }
    Path root = Path.of(top.get(0));
    return new Repo(new Git(root), root);
  }

  Path top() {
    return top;
  }

  List<String> changed(String base) {
    return new TreeSet<>(
            Stream.of(
                    git.nulSeparated("diff", "-z", "--name-only", "--no-renames", base + "...HEAD"),
                    git.nulSeparated("diff", "-z", "--name-only", "--no-renames", "HEAD"),
                    git.nulSeparated("ls-files", "-z", "--others", "--exclude-standard"))
                .flatMap(List::stream)
                .toList())
        .stream().toList();
  }

  boolean exists(String path) {
    return Files.exists(top.resolve(path));
  }

  boolean tracked(String path) {
    return !git.lines("ls-files", "--", path).isEmpty();
  }

  List<String> trackedFiles(String directory) {
    return git.lines("ls-files", "--", directory);
  }

  List<String> filesIn(List<String> directories) {
    return listings.computeIfAbsent(
        directories,
        key ->
            git.lines(
                Stream.concat(
                        Stream.of("ls-files", "--cached", "--others", "--exclude-standard", "--"),
                        key.stream())
                    .toArray(String[]::new)));
  }

  boolean holds(String file, Predicate<String> holds) {
    return Files.isRegularFile(top.resolve(file)) && holds.test(texts.of(file));
  }

  List<String> linesOf(String file) {
    return Files.isRegularFile(top.resolve(file))
        ? texts.of(file).lines().toList()
        : List.of();
  }

  List<String> filesWhoseText(Predicate<String> holds, List<String> directories) {
    return filesIn(directories).stream()
        .filter(this::isSource)
        .filter(file -> holds.test(texts.of(file)))
        .toList();
  }

  List<String> filesWithWord(String wordRegex, List<String> directories) {
    Predicate<Set<String>> present =
        wordRegex.matches("\\w+")
            ? words -> words.contains(wordRegex)
            : words -> words.stream().anyMatch(Pattern.compile(wordRegex).asMatchPredicate());
    return filesIn(directories).stream()
        .filter(this::isSource)
        .filter(file -> present.test(texts.wordsOf(file)))
        .toList();
  }

  private boolean isSource(String file) {
    Path path = top.resolve(file);
    try {
      return Files.isRegularFile(path) && Files.size(path) <= SCAN_LIMIT_BYTES;
    } catch (IOException e) {
      throw new UncheckedIOException("cannot size " + path, e);
    }
  }
}
