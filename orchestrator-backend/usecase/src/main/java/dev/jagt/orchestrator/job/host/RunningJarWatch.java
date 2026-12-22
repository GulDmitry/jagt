package dev.jagt.orchestrator.job.host;

import dev.jagt.orchestrator.flow.role.Point;
import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.notify.Notifications;
import dev.jagt.orchestrator.port.channel.Notification;
import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.port.host.Supervisor;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.time.Duration;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * A rebuild replaces {@code jagt.jar} at the same inode, so already-loaded classes keep working and
 * the next first-time load dies with {@code NoClassDefFoundError}, which reads like a bug in the
 * endpoints answering 500. It only REPORTS; the fix is a restart.
 */
@Service
@Slf4j
public class RunningJarWatch implements BackgroundJob {
  private boolean warnedOwnJar;

  private final Notifications notifications;
  private final Supervisor supervisor;

  /** Null when this JVM is not running from a jar at all, and there is nothing to watch. */
  private final @Nullable Path jar;

  /** Null when there is nothing to watch; holds the real file behind {@link #jar} and its stamp. */
  private final @Nullable Watch watch;

  private boolean reported;

  /** The name {@code bootJar} writes, and the one a build in this tree overwrites in place. */
  private static final String BUILD_OUTPUT = "jagt.jar";

  /** Where {@code bootJar} writes it; an installed {@code jagt.jar} is not under a build folder. */
  private static final String BUILD_DIR = "build";

  private static final String BUILD_LIBS = "libs";

  @Override
  public String id() {
    return "jarwatch";
  }

  @Override
  public String describe() {
    return "notice when the jar this process runs from was rebuilt underneath it";
  }

  @Override
  public Duration every() {
    return Duration.ofMinutes(1);
  }

  /**
   * A build in this tree will rewrite THIS file, and the process then dies on whatever class it had
   * not loaded yet — most visibly on the way out, the first exception-carrying log line needing a
   * logback class.
   */
  private void warnOnceAboutTheBuildsOwnJar() {
    if (warnedOwnJar || !runningTheBuildsOwnJar()) {
      return;
    }
    warnedOwnJar = true;
    log.atWarn()
        .setMessage("running jar unstaged")
        .addKeyValue("jar", jar)
        .addKeyValue("effect", "next ./gradlew build corrupts this process")
        .addKeyValue("fix", "./gradlew stageJar && java -jar build/libs/jagt-run.jar")
        .log();
  }

  public RunningJarWatch(Notifications notifications, HostMachine host, Supervisor supervisor) {
    this.notifications = notifications;
    this.supervisor = supervisor;
    this.jar = host.jar().orElse(null);
    Watch found = null;
    if (jar != null) {
      try {
        found = inspect(jar);
      } catch (IOException e) {
        log.atWarn()
            .setMessage("running jar unreadable")
            .addKeyValue("jar", jar)
            .addKeyValue("cause", e.toString())
            .addKeyValue("effect", "the jar is not watched")
            .log();
      }
    }
    watch = found;
  }

  /**
   * Whether this process is running the jar the build rewrites, rather than a staged copy of it or
   * an installed release.
   */
  boolean runningTheBuildsOwnJar() {
    if (jar == null || !BUILD_OUTPUT.equals(jar.getFileName().toString())) {
      return false;
    }
    Path libs = jar.getParent();
    Path build = libs == null ? null : libs.getParent();
    return libs != null
        && build != null
        && BUILD_LIBS.equals(String.valueOf(libs.getFileName()))
        && BUILD_DIR.equals(String.valueOf(build.getFileName()));
  }

  /** Source-build advice only for the build's own jar; any other jar is cured by a restart. */
  String rewriteFix() {
    return runningTheBuildsOwnJar()
        ? "./gradlew stageJar && java -jar build/libs/jagt-run.jar"
        : "restart jagt";
  }

  @Override
  public void run() {
    warnOnceAboutTheBuildsOwnJar();
    if (jar == null || watch == null || reported) {
      return;
    }
    Finding finding;
    try {
      finding = checkJar(jar, watch);
    } catch (IOException e) {
      log.atWarn()
          .setMessage("running jar unreadable")
          .addKeyValue("jar", jar)
          .addKeyValue("cause", e.toString())
          .addKeyValue("effect", "no rewrite judged this minute")
          .log();
      return;
    }
    if (finding == Finding.NONE) {
      return;
    }
    reported = true;
    if (finding == Finding.NEWER) {
      log.atInfo()
          .setMessage("newer build staged")
          .addKeyValue("jar", jar)
          .addKeyValue("fix", rewriteFix())
          .log();
      notifications.send(
          Notification.install(
              Point.INSTALL.id(),
              "restart needed",
              supervisor.supervised()
                  ? "a newer build is staged — press `restart` on the board"
                  : "a newer build is staged — restart to run it"));
      return;
    }
    log.atError()
        .setMessage("running jar rewritten")
        .addKeyValue("jar", jar)
        .addKeyValue("effect", "class loading corrupt")
        .addKeyValue("fix", rewriteFix())
        .log();
    notifications.send(
        Notification.install(
            Point.INSTALL.id(),
            "restart needed",
            supervisor.supervised()
                ? "the running jar was rebuilt — press `restart` on the board"
                : "the running jar was rebuilt — parts of the board will fail until you restart"));
  }

  private Finding checkJar(Path jar, Watch watched) throws IOException {
    Watch current = inspect(jar);
    if (current != null && !current.resolved().equals(watched.resolved())) {
      return Finding.NEWER;
    }
    Watch file = current != null ? current : inspect(watched.resolved());
    return file == null || rewritten(watched.atStartup(), file.atStartup())
        ? Finding.CORRUPT
        : Finding.NONE;
  }

  private static @Nullable Watch inspect(Path jar) throws IOException {
    try {
      Path real = jar.toRealPath();
      return new Watch(
          real, new Stamp(Files.getLastModifiedTime(real).toMillis(), Files.size(real)));
    } catch (NoSuchFileException _) {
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

  private record Watch(Path resolved, Stamp atStartup) {}

  private enum Finding {
    NONE,
    NEWER,
    CORRUPT
  }
}
