package dev.jagt.orchestrator.service.worktree.code;

import dev.jagt.orchestrator.flow.view.Refusal;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Optional;

final class CodeFiles {

  private CodeFiles() {}

  static String clipped(String line) {
    return line.length() > WorktreeCode.MAX_LINE ? line.substring(0, WorktreeCode.MAX_LINE) : line;
  }

  static Optional<String> decoded(byte[] bytes) {
    try {
      return Optional.of(
          StandardCharsets.UTF_8
              .newDecoder()
              .onMalformedInput(CodingErrorAction.REPORT)
              .onUnmappableCharacter(CodingErrorAction.REPORT)
              .decode(ByteBuffer.wrap(bytes))
              .toString());
    } catch (CharacterCodingException _) {
      return Optional.empty();
    }
  }

  /** Every symlink resolved: a file whose real path leaves the worktree is refused. */
  static Path confined(Path root, String path) {
    Path joined = root.resolve(path).normalize();
    if (!joined.startsWith(root)
        || joined.equals(root)
        || joined.startsWith(root.resolve(WorktreeCode.GIT_DIR))) {
      throw Refusal.byState("'" + path + "' is outside the worktree.");
    }
    try {
      return realFile(root, joined, path);
    } catch (NoSuchFileException _) {
      throw Refusal.byState("No file '" + path + "' in the worktree.");
    } catch (IOException e) {
      throw new UncheckedIOException("Cannot resolve " + path, e);
    }
  }

  private static Path realFile(Path root, Path joined, String path) throws IOException {
    Path real = joined.toRealPath();
    if (!real.startsWith(root) || !Files.isRegularFile(real)) {
      throw Refusal.byState("'" + path + "' is outside the worktree or not a file.");
    }
    return real;
  }
}
