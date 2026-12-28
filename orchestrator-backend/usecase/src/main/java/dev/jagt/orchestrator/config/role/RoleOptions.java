package dev.jagt.orchestrator.config.role;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.AccessLevel;
import lombok.With;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.convert.DurationStyle;

/**
 * A role folder's {@code role.yml} over its {@code .dist}, read on every call so an edit holds
 * without a restart; {@code enabled} alone is jagt.yml's. {@code unread} names each value the
 * folder writes that could not be read, its default standing in.
 */
@With
public record RoleOptions(
    boolean enabled,
    String model,
    List<Environment> environments,
    Flows flows,
    List<String> mcp,
    String workspace,
    @With(AccessLevel.NONE) Layout layout,
    List<String> unread) {

  private static final String NONE = "none";

  public RoleOptions {
    environments = List.copyOf(environments);
    mcp = List.copyOf(mcp);
    unread = List.copyOf(unread);
  }

  public static RoleOptions defaults() {
    return new RoleOptions(
        false, "", List.of(), Flows.defaults(), List.of(), "", Layout.defaults(), List.of());
  }

  /** A {@code role.yml} that does not parse leaves the {@code .dist} standing, as the role does. */
  public static RoleOptions read(Path folder) {
    List<Path> layers =
        Stream.of("role.yml.dist", "role.yml").map(folder::resolve).filter(Files::exists).toList();
    if (layers.isEmpty()) {
      return defaults();
    }
    try {
      return of(RoleDefinitions.tree(layers), folder);
    } catch (org.yaml.snakeyaml.error.YAMLException _) {
      return of(RoleDefinitions.tree(layers.subList(0, 1)), folder);
    }
  }

  public boolean workspaceMergeRequest() {
    return layout.mergeRequest();
  }

  public Optional<Path> workspacePath() {
    return workspace.isEmpty() ? Optional.empty() : Optional.of(Path.of(workspace));
  }

  public boolean allows(String baseUrl) {
    return environments.stream().anyMatch(environment -> baseUrl.equals(environment.url()));
  }

  public String flowsPathOrBlank() {
    return flows.used() ? flows.path() : "";
  }

  private static RoleOptions of(@Nullable Object tree, Path folder) {
    Map<?, ?> document = tree instanceof Map<?, ?> found ? found : Map.of();
    Map<?, ?> flows = section(document, "flows");
    String timeout = text(flows, "timeout");
    Optional<Duration> parsed = duration(timeout);
    Map<?, ?> workspace = section(document, "workspace");
    String mergeRequest = text(workspace, "mergeRequest");
    return new RoleOptions(
        false,
        text(document, "model"),
        environments(document),
        flows(flows, parsed.orElse(Flows.defaults().timeout())),
        words(section(document, "tools").get("mcp")),
        workspace(writtenWorkspace(document, workspace), folder),
        Layout.of(workspace),
        problems(timeout, parsed, mergeRequest));
  }

  private static Map<?, ?> section(Map<?, ?> document, String key) {
    return document.get(key) instanceof Map<?, ?> named ? named : Map.of();
  }

  private static List<String> words(@Nullable Object listed) {
    return listed instanceof List<?> items
        ? items.stream().map(String::valueOf).toList()
        : List.of();
  }

  private static String writtenWorkspace(Map<?, ?> document, Map<?, ?> workspace) {
    return document.get("workspace") instanceof Map<?, ?>
        ? text(workspace, "path")
        : text(document, "workspace");
  }

  private static List<String> problems(
      String timeout, Optional<Duration> parsed, String mergeRequest) {
    return Stream.of(
            timeout.isEmpty() || parsed.isPresent()
                ? ""
                : "flows.timeout " + timeout + " is no duration such as 10m",
            mergeRequest.isEmpty() || "true".equals(mergeRequest) || "false".equals(mergeRequest)
                ? ""
                : "workspace.mergeRequest " + mergeRequest + " is neither true nor false")
        .filter(problem -> !problem.isEmpty())
        .toList();
  }

  private static String workspace(String written, Path folder) {
    return written.isEmpty() || NONE.equals(written)
        ? ""
        : folder.toAbsolutePath().resolve(written).normalize().toString();
  }

  private static Optional<Duration> duration(String written) {
    try {
      return written.isEmpty()
          ? Optional.empty()
          : Optional.of(DurationStyle.detectAndParse(written));
    } catch (IllegalArgumentException _) {
      return Optional.empty();
    }
  }

  private static List<Environment> environments(Map<?, ?> document) {
    return document.get("environments") instanceof List<?> listed
        ? listed.stream()
            .filter(Map.class::isInstance)
            .map(Map.class::cast)
            .map(entry -> new Environment(text(entry, "url"), text(entry, "landed")))
            .filter(environment -> !environment.url().isEmpty())
            .toList()
        : List.of();
  }

  private static Flows flows(Map<?, ?> flows, Duration timeout) {
    String driver = text(flows, "driver");
    return new Flows(
        driver.isEmpty() ? NONE : driver,
        text(flows, "path"),
        words(flows.get("command")),
        timeout,
        words(flows.get("setup")),
        words(flows.get("lock")));
  }

  private static String text(Map<?, ?> document, String key) {
    return Objects.toString(document.get(key), "").strip();
  }

  /** Where the workspace keeps each kind of file, relative to it, and whether jagt proposes it. */
  public record Layout(
      boolean mergeRequest, String index, String steps, String flows, String scenarios) {

    public static Layout defaults() {
      return new Layout(false, "index.md", "steps", "flows", "scenarios");
    }

    /** Each {@code {workspace.<key>}} of a brief, named by this layout. */
    public String fill(String brief) {
      return brief
          .replace("{workspace.index}", index)
          .replace("{workspace.steps}", steps)
          .replace("{workspace.flows}", flows)
          .replace("{workspace.scenarios}", scenarios);
    }

    private static Layout of(Map<?, ?> workspace) {
      Layout shipped = defaults();
      return new Layout(
          Boolean.parseBoolean(text(workspace, "mergeRequest")),
          or(text(workspace, "index"), shipped.index()),
          or(text(workspace, "steps"), shipped.steps()),
          or(text(workspace, "flows"), shipped.flows()),
          or(text(workspace, "scenarios"), shipped.scenarios()));
    }

    private static String or(String written, String shipped) {
      return written.isEmpty() ? shipped : written;
    }
  }

  /** {@code landed} answers once the change is up, where the host reports no deploy job. */
  public record Environment(String url, String landed) {}

  @With
  public record Flows(
      String driver,
      String path,
      List<String> command,
      Duration timeout,
      @With(AccessLevel.NONE) List<String> setup,
      @With(AccessLevel.NONE) List<String> lock) {

    public Flows {
      command = List.copyOf(command);
      setup = List.copyOf(setup);
      lock = List.copyOf(lock);
    }

    public static Flows defaults() {
      return new Flows(NONE, "", List.of(), Duration.ofMinutes(10), List.of(), List.of());
    }

    public boolean used() {
      return !NONE.equals(driver);
    }
  }
}
