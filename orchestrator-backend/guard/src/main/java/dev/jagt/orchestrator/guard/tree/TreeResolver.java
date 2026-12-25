package dev.jagt.orchestrator.guard.tree;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * Places a file in its working tree: the tree's root with symbolic links resolved, whether it is a
 * linked worktree, the checkout that owns it and the branch it stands on. One file reached by two
 * spellings, such as a symlinked prefix, resolves to one tree and one tree-relative path.
 */
public final class TreeResolver {

  private static final String GIT = ".git";
  private static final String GITDIR = "gitdir: ";
  private static final String HEAD_REF = "ref: refs/heads/";

  /**
   * The file in its tree; a folder or file not made yet is read from its nearest existing folder.
   */
  public Optional<Located> locate(Path file) {
    Path absolute = file.toAbsolutePath().normalize();
    Path existing = absolute.getParent();
    while (existing != null && !Files.isDirectory(existing)) {
      existing = existing.getParent();
    }
    if (existing == null) {
      return Optional.empty();
    }
    Path folder = existing;
    Path rest = folder.relativize(absolute);
    return tree(folder).map(tree -> new Located(tree, relative(tree, folder, rest)));
  }

  public Optional<Tree> tree(Path directory) {
    for (Path at = real(directory); at != null; at = at.getParent()) {
      if (Files.exists(at.resolve(GIT))) {
        return Optional.of(describe(at));
      }
    }
    return Optional.empty();
  }

  private static String relative(Tree tree, Path existing, Path rest) {
    return tree.root().relativize(real(existing)).resolve(rest).toString();
  }

  private static Tree describe(Path root) {
    Path marker = root.resolve(GIT);
    if (Files.isDirectory(marker)) {
      return new Tree(root, root, false, ref(marker));
    }
    String pointer = read(marker).strip();
    if (!pointer.startsWith(GITDIR)) {
      return new Tree(root, root, true, null);
    }
    Path gitDir = root.resolve(pointer.substring(GITDIR.length())).normalize();
    Path common = gitDir.resolve(read(gitDir.resolve("commondir")).strip()).normalize();
    Path checkout = common.getParent() == null ? root : real(common.getParent());
    return new Tree(root, checkout, true, ref(gitDir));
  }

  private static Path real(Path path) {
    try {
      return path.toRealPath();
    } catch (IOException e) {
      throw new UncheckedIOException("cannot resolve " + path, e);
    }
  }

  private static @Nullable String ref(Path gitDir) {
    Path headFile = gitDir.resolve("HEAD");
    String head = Files.exists(headFile) ? read(headFile).strip() : "";
    return head.startsWith(HEAD_REF) ? head.substring(HEAD_REF.length()) : null;
  }

  private static String read(Path file) {
    try {
      return Files.readString(file);
    } catch (IOException e) {
      throw new UncheckedIOException("cannot read " + file, e);
    }
  }

  /** A working tree: its root, the checkout holding its repository, and its branch if any. */
  public record Tree(Path root, Path checkout, boolean linked, @Nullable String ref) {}

  /** A file in a tree, named from the tree's root. */
  public record Located(Tree tree, String relative) {}
}
