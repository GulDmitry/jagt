package dev.jagt.orchestrator.job.host;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/** Reads what a jar file looked like: the real file behind a link and its two cheap facts. */
@Service
@Slf4j
public class JarStamps {

  /** {@code null} where the jar is gone; throws where it exists and cannot be read. */
  @Nullable Watch inspect(Path jar) {
    try {
      Path real = jar.toRealPath();
      return new Watch(
          real, new Stamp(Files.getLastModifiedTime(real).toMillis(), Files.size(real)));
    } catch (NoSuchFileException _) {
      return null;
    } catch (IOException e) {
      throw new UncheckedIOException("cannot read " + jar, e);
    }
  }

  /** What the jar was at startup; a jar that cannot be read is not watched. */
  @Nullable Watch inspectAtStart(Path jar) {
    try {
      return inspect(jar);
    } catch (UncheckedIOException e) {
      log.atWarn()
          .setMessage("running jar unreadable")
          .addKeyValue("jar", jar)
          .addKeyValue("cause", String.valueOf(e.getCause()))
          .addKeyValue("effect", "the jar is not watched")
          .log();
      return null;
    }
  }

  /** A rewrite, not a read: either fact changing is enough, and a file that VANISHED counts too. */
  static boolean rewritten(Stamp atStartup, @Nullable Stamp now) {
    return now == null
        || now.lastModified() != atStartup.lastModified()
        || now.size() != atStartup.size();
  }

  /**
   * What a jar file looked like: the two cheap facts that a rewrite cannot leave both unchanged.
   */
  record Stamp(long lastModified, long size) {}

  record Watch(Path resolved, Stamp atStartup) {}
}
