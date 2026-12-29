package dev.jagt.orchestrator.stand.realwork.home;

import dev.jagt.orchestrator.stand.FakeGlab;
import dev.jagt.orchestrator.stand.ServerHome;
import dev.jagt.orchestrator.stand.StandConfig;
import dev.jagt.orchestrator.stand.realwork.ExampleProject;
import dev.jagt.orchestrator.stand.realwork.RealWorkCase;
import dev.jagt.orchestrator.stand.realwork.RealWorkCase.Host;
import java.io.IOException;
import java.net.InetAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/**
 * The home one case runs in: its projects as local repositories, its tickets in the tracker file
 * and its track's starter. {@code seeds} holds the seed trees; a dry run puts a scripted session in
 * the agent's place. {@code glabPort} is the port the stand host answers a GitLab case's {@code
 * glab} on.
 */
public record RealWorkHome(RealWorkCase work, RunTrack track, boolean dry, Path seeds, int glabPort)
    implements ServerHome {

  private static final String TICKETS = "TICKETS.md";
  private static final String SESSION = "dry-session.sh";

  @Override
  public void write(Path shipped, Place place, String password) throws IOException {
    HomePaths paths = new HomePaths(place.root());
    SeedRepository repository = new SeedRepository(seeds, paths);
    for (ExampleProject project : work.projects()) {
      repository.create(project, work.id());
    }
    Files.writeString(paths.tickets(), tickets());
    StandConfig.install(shipped, place.root());
    Files.writeString(paths.passwordHash(), new BCryptPasswordEncoder().encode(password));
    if (work.host() == Host.GITLAB) {
      String reach =
          place.image()
              ? "host.docker.internal"
              : InetAddress.getLoopbackAddress().getHostAddress();
      StandConfig.glab(place.root(), "http://" + reach + ":" + glabPort);
    }
    HomePaths inside = new HomePaths(place.inside());
    Files.writeString(
        paths.session(),
        Files.readString(seeds.resolve(SESSION))
            .replace("@PORT@", Integer.toString(place.port()))
            .replace("@HEARD@", inside.heard().toString())
            .replace("@REQUEST@", request(inside))
            .replace("@REVIEW_READ@", work.host() == Host.GITLAB ? FakeGlab.REVIEW_READ : ""));
    Files.setPosixFilePermissions(paths.session(), PosixFilePermissions.fromString("rwxr-xr-x"));
    Files.writeString(
        place.root().resolve("jagt.yml"),
        new TrackStarter(track, work.projects(), work.host(), dry)
            .jagtYml(Files.readString(shipped.resolve(track.starter())), place));
  }

  private String request(HomePaths inside) {
    if (work.host() != Host.GITLAB) {
      return "";
    }
    String project = inside.remote(work.projects().getFirst()).toString();
    return ",\"reviewRequestUrl\":\"https://"
        + TrackStarter.GITLAB_HOST
        + project.substring(0, project.length() - ".git".length())
        + "/-/merge_requests/1\"";
  }

  private String tickets() throws IOException {
    StringBuilder file = new StringBuilder();
    if (!work.projects().isEmpty()) {
      Path seeded = seeds.resolve(work.projects().getFirst().folder()).resolve(TICKETS);
      file.append(Files.readString(seeded).stripTrailing()).append('\n');
    }
    String body = work.arrives().body();
    for (String ticket : work.arrives().tickets()) {
      file.append("\n- [ ] **").append(ticket).append("**\n");
      if (!body.isEmpty()) {
        file.append("  ").append(body).append('\n');
      }
      body = "";
    }
    return file.toString();
  }
}
