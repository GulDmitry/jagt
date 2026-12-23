package dev.jagt.orchestrator.stand.realwork.home;

import dev.jagt.orchestrator.stand.ServerHome;
import dev.jagt.orchestrator.stand.StandConfig;
import dev.jagt.orchestrator.stand.realwork.ExampleProject;
import dev.jagt.orchestrator.stand.realwork.RealWorkCase;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/**
 * The home one case runs in: its projects as local repositories, its tickets in the tracker file
 * and its track's starter. {@code seeds} holds the seed trees; a dry run puts a scripted session in
 * the agent's place.
 */
public record RealWorkHome(RealWorkCase work, RunTrack track, boolean dry, Path seeds)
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
    Files.writeString(
        paths.session(),
        Files.readString(seeds.resolve(SESSION)).replace("@PORT@", Integer.toString(place.port())));
    Files.setPosixFilePermissions(paths.session(), PosixFilePermissions.fromString("rwxr-xr-x"));
    Files.writeString(
        place.root().resolve("jagt.yml"),
        new TrackStarter(track, work.projects(), dry)
            .jagtYml(Files.readString(shipped.resolve(track.starter())), place));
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
