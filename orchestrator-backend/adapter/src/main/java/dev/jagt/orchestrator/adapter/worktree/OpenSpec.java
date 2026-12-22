package dev.jagt.orchestrator.adapter.worktree;

import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.worktree.Specs;
import dev.jagt.orchestrator.service.OneLine;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.MissingNode;

@Slf4j
@Component
public class OpenSpec implements Specs {

  private static final String HOME = "openspec";

  private static final JsonMapper MAPPER = new JsonMapper();

  private final OpenSpecCli cli;

  public OpenSpec(OpenSpecCli cli) {
    this.cli = cli;
  }

  @Override
  public Optional<String> owed(Path worktree, @Nullable String root, String taskId) {
    Home home = Home.of(worktree, root);
    if (!home.keepsSpecs()) {
      return Optional.empty();
    }
    if (home.misnamed()) {
      return Optional.of(home.misnamedRefusal());
    }
    String change = changeName(taskId);
    try {
      List<String> open = ChangeFolders.open(home.changes(), change);
      if (open.isEmpty()) {
        return ChangeFolders.archived(home.changes(), change)
            ? Optional.empty()
            : Optional.of(home.howToOpen(change));
      }
      cli.requireSupported(home.directory());
      String refused =
          open.stream()
              .map(name -> refusal(home, name).or(() -> archiveRefusal(home, name)))
              .flatMap(Optional::stream)
              .collect(Collectors.joining("\n"));
      return refused.isEmpty() ? Optional.empty() : Optional.of(refused);
    } catch (UncheckedIOException e) {
      return Optional.of(
          "could not read "
              + home.shown()
              + "/changes: "
              + Objects.requireNonNull(e.getCause()).getMessage());
    }
  }

  @Override
  public void fold(Path worktree, @Nullable String root, String taskId) {
    Home home = Home.of(worktree, root);
    if (!home.keepsSpecs()) {
      return;
    }
    if (home.misnamed()) {
      throw new PortFailure(home.misnamedRefusal());
    }
    List<String> open = ChangeFolders.open(home.changes(), changeName(taskId));
    if (!open.isEmpty()) {
      cli.requireSupported(home.directory());
    }
    for (String name : open) {
      refusal(home, name)
          .ifPresent(refused -> {
            throw new PortFailure(refused);
          });
      OpenSpecCli.ArchiveReport report =
          OpenSpecCli.ArchiveReport.of(cli.run(home.directory(), archive(name)));
      report
          .refusal()
          .ifPresent(refused -> {
            throw new PortFailure(home.header(name, "cannot be archived") + refused);
          });
      report
          .warnings()
          .forEach(warning ->
              log.atWarn()
                  .setMessage("archive warned")
                  .addKeyValue("ref", name)
                  .addKeyValue("said", OneLine.clipped(warning))
                  .log());
    }
  }

  private static List<String> archive(String name) {
    return List.of("archive", name, "-y", "--json");
  }

  static String changeName(String taskId) {
    return taskId.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
  }

  private Optional<String> refusal(Home home, String name) {
    return proposalRefusal(home, name).or(() -> validatorRefusal(home, name));
  }

  private static Optional<String> proposalRefusal(Home home, String name) {
    return Files.isRegularFile(home.changes().resolve(name).resolve("proposal.md"))
        ? Optional.empty()
        : Optional.of(
            home.header(name, "holds no proposal.md")
                + "write it as `openspec instructions proposal --change "
                + name
                + "` says");
  }

  /**
   * `archive -y` validates without `--strict`, so a warning passes it; a delta it cannot apply is
   * an INFO issue of the validator at exit 0. Any issue refuses.
   */
  private Optional<String> validatorRefusal(Home home, String name) {
    Processes.Result result =
        cli.run(
            home.directory(),
            List.of(
                "validate", name, "--type", "change", "--strict", "--no-interactive", "--json"));
    JsonNode item;
    try {
      item = MAPPER.readTree(result.stdout()).path("items").path(0);
    } catch (JacksonException _) {
      item = MissingNode.getInstance();
    }
    if (item.isMissingNode()) {
      return Optional.of(home.header(name, "does not validate") + OpenSpecCli.raw(result));
    }
    List<String> issues = new ArrayList<>();
    for (JsonNode issue : item.path("issues")) {
      issues.add(
          issue.path("level").asString()
              + " "
              + issue.path("path").asString()
              + ": "
              + issue.path("message").asString());
    }
    if (issues.isEmpty() && result.exitCode() == 0) {
      return Optional.empty();
    }
    return Optional.of(
        home.header(name, "does not validate")
            + (issues.isEmpty() ? OpenSpecCli.raw(result) : String.join("\n", issues)));
  }

  /** Archive checks the merged spec and retirement, which the validator leaves to it. */
  private Optional<String> archiveRefusal(Home home, String name) {
    try (ChangeFolders.Trial trial = ChangeFolders.Trial.of(home.folder(), name)) {
      return OpenSpecCli.ArchiveReport.of(cli.run(trial.directory(), archive(name)))
          .refusal()
          .map(refused -> home.header(name, "cannot be archived") + refused);
    } catch (IOException e) {
      throw new PortFailure("could not try archiving " + name + ": " + e.getMessage(), e);
    }
  }

  /** The CLI reads the specs only from an `openspec` folder of the directory it runs in. */
  private record Home(Path folder, String shown) {

    static Home of(Path worktree, @Nullable String root) {
      String shown = root == null || root.isBlank() ? HOME : Path.of(root).normalize().toString();
      return new Home(worktree.resolve(shown), shown);
    }

    boolean keepsSpecs() {
      return Files.isDirectory(folder);
    }

    boolean misnamed() {
      return !HOME.equals(Objects.requireNonNull(folder.getFileName()).toString());
    }

    String misnamedRefusal() {
      return shown + " is not a folder named " + HOME + ", the only one the openspec CLI reads";
    }

    Path directory() {
      return Objects.requireNonNull(folder.getParent());
    }

    String header(String name, String problem) {
      return shown
          + "/changes/"
          + name
          + " "
          + problem
          + " — fix every line and hand back again:\n";
    }

    String howToOpen(String change) {
      return "this repository records its behaviour in "
          + shown
          + "/specs, and your hand-back carries no change: where no behaviour changes, set"
          + " `skip_specs: true` in the .openspec.yaml of the change `openspec new change "
          + change
          + "` opens in "
          + directory()
          + "; else write that change's delta under "
          + shown
          + "/changes/"
          + change
          + "/specs/, its format and rules in `openspec instructions specs --change "
          + change
          + "`";
    }

    Path changes() {
      return folder.resolve("changes");
    }
  }
}
