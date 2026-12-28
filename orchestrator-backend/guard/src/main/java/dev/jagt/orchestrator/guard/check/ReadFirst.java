package dev.jagt.orchestrator.guard.check;

import dev.jagt.orchestrator.guard.tree.ReadIndex;
import dev.jagt.orchestrator.guard.tree.RuleDocs;
import dev.jagt.orchestrator.guard.tree.TreeResolver;
import dev.jagt.orchestrator.guard.tree.TreeResolver.Located;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Refuses an edit of a file a path-scoped rule covers until the session, or an agent of it, has
 * read the doc that rule names, whole. Only the edited file's own tree counts: a read of the same
 * doc in that tree passes, whichever path spelled it; another tree's copy does not.
 */
public final class ReadFirst implements CommandCheck {

  private static final String UNCOVERED = "backlog/";

  private final TreeResolver trees;
  private final ReadIndex reads;

  public ReadFirst(TreeResolver trees, ReadIndex reads) {
    this.trees = trees;
    this.reads = reads;
  }

  /** The edited file's path and the session transcript's path, tab-separated. */
  @Override
  public Verdict judge(String input) {
    String[] fields = input.strip().split("\t", -1);
    boolean folderMade = fields.length > 1 && isInMadeFolder(fields[0]);
    if (!folderMade || !Files.isReadable(Path.of(fields[1]))) {
      return Verdict.pass();
    }
    return trees
        .locate(Path.of(fields[0]))
        .filter(file -> !file.relative().startsWith(UNCOVERED))
        .map(file -> verdict(file, Path.of(fields[1])))
        .orElseGet(Verdict::pass);
  }

  private static boolean isInMadeFolder(String file) {
    if (file.isEmpty()) {
      return false;
    }
    Path parent = Path.of(file).toAbsolutePath().getParent();
    return parent != null && Files.isDirectory(parent);
  }

  private Verdict verdict(Located file, Path transcript) {
    try {
      List<String> docs = RuleDocs.of(file.tree().root()).docsCovering(file.relative());
      if (docs.isEmpty()) {
        return Verdict.pass();
      }
      List<String> done = reads.wholeReads(transcript);
      List<String> missing = docs.stream().filter(doc -> !wasRead(file, doc, done)).toList();
      return missing.isEmpty()
          ? Verdict.pass()
          : Verdict.refuse(refusal(file.relative(), file.tree().root(), missing));
    } catch (IOException e) {
      throw new UncheckedIOException("cannot read the session index of " + transcript, e);
    }
  }

  private boolean wasRead(Located file, String doc, List<String> done) {
    return done.stream()
        .filter(path -> path.endsWith("/" + doc))
        .map(path -> trees.locate(Path.of(path)))
        .anyMatch(read ->
            read.isPresent()
                && read.get().tree().root().equals(file.tree().root())
                && read.get().relative().equals(doc));
  }

  private static String refusal(String relative, Path root, List<String> missing) {
    return "Refused: a path-scoped rule covers "
        + relative
        + "; Read first: "
        + missing.stream().map(doc -> root.resolve(doc).toString()).collect(Collectors.joining(" "))
        + " (AGENTS.md, Read before you plan or change), each whole: no offset or limit.";
  }
}
