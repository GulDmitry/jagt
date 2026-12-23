package dev.jagt.orchestrator.job.host;

import dev.jagt.orchestrator.port.host.ReleaseFeed;
import dev.jagt.orchestrator.service.release.Sha256;
import dev.jagt.orchestrator.service.release.Versions;
import dev.jagt.orchestrator.task.text.AtomicFiles;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import org.springframework.util.FileSystemUtils;

@Component
@Slf4j
public class ReleaseStaging {

  private static final String JAR = Versions.JAR;

  private final ReleaseFeed feed;

  public ReleaseStaging(ReleaseFeed feed) {
    this.feed = feed;
  }

  void keep(Path versions, String version) {
    @Nullable Path staging = null;
    try {
      staging = Files.createTempDirectory(versions.getParent(), ".staging.");
      Path ready = stage(staging, version);
      Files.move(ready, versions.resolve(version), StandardCopyOption.ATOMIC_MOVE);
      log.atInfo()
          .setMessage("release kept")
          .addKeyValue("ref", version)
          .addKeyValue("path", versions.resolve(version))
          .log();
    } catch (IOException e) {
      log.atWarn()
          .setMessage("release discarded")
          .addKeyValue("ref", version)
          .addKeyValue("cause", e.toString())
          .addKeyValue("effect", "nothing kept, the installed versions stay as they were")
          .setCause(e)
          .log();
    } finally {
      sweep(staging);
    }
  }

  void sweepLeftovers(Path root) {
    try (DirectoryStream<Path> leftovers = Files.newDirectoryStream(root, ".staging.*")) {
      leftovers.forEach(ReleaseStaging::sweep);
    } catch (IOException e) {
      log.atWarn()
          .setMessage("staging leftovers not listed")
          .addKeyValue("path", root)
          .addKeyValue("cause", e.toString())
          .addKeyValue("effect", "an interrupted run's hidden folders stay until the next check")
          .setCause(e)
          .log();
    }
  }

  private Path stage(Path staging, String version) throws IOException {
    String name = "jagt-" + version + ".jar";
    Path jar = staging.resolve(name);
    Path sums = staging.resolve("jagt-" + version + ".sha256");
    feed.jar(version, jar);
    feed.checksums(version, sums);
    String want = Sha256.listed(sums, name);
    String got = Sha256.of(jar);
    if (!got.equalsIgnoreCase(want)) {
      throw new IOException("checksum mismatch for " + name);
    }
    Path folder = Files.createDirectory(staging.resolve(version));
    Files.move(jar, folder.resolve(JAR));
    AtomicFiles.write(folder.resolve(Versions.SUM), want + "  " + JAR + "\n");
    return folder;
  }

  private static void sweep(@Nullable Path staging) {
    if (staging == null) {
      return;
    }
    try {
      FileSystemUtils.deleteRecursively(staging);
    } catch (IOException e) {
      log.atWarn()
          .setMessage("staging left behind")
          .addKeyValue("path", staging)
          .addKeyValue("cause", e.toString())
          .addKeyValue("effect", "a hidden folder stays in the install root")
          .setCause(e)
          .log();
    }
  }
}
