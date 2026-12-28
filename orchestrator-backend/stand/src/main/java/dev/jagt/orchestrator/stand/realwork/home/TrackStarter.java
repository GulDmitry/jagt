package dev.jagt.orchestrator.stand.realwork.home;

import dev.jagt.orchestrator.stand.ServerHome;
import dev.jagt.orchestrator.stand.StandFailure;
import dev.jagt.orchestrator.stand.realwork.ExampleProject;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * A track's shipped starter rewritten for a run's home. A dry run also swaps the agent for the
 * scripted session and turns off every role that would call a model.
 */
record TrackStarter(RunTrack track, List<ExampleProject> projects, boolean dry) {

  private static final String CODE_REVIEWER =
      "(?<=    code-reviewer:[^\\n]{0,200}\\n      enabled: )true";

  String jagtYml(String dist, ServerHome.Place place) {
    HomePaths inside = new HomePaths(place.inside());
    List<Edit> edits = new ArrayList<>();
    edits.add(new Edit("    my-project:\\n(?:      .*\\n)+", projectBlocks(inside)));
    edits.addAll(track == RunTrack.SERVER ? server(place, inside) : desktop(inside));
    if (dry) {
      edits.addAll(track == RunTrack.SERVER ? serverDry(inside) : desktopDry(inside));
      edits.add(new Edit(CODE_REVIEWER, "false"));
    }
    String text = dist;
    for (Edit edit : edits) {
      text = edit.on(text, track.starter());
    }
    return text;
  }

  private String projectBlocks(HomePaths inside) {
    return projects.stream().map(project -> block(project, inside)).collect(Collectors.joining());
  }

  private String block(ExampleProject project, HomePaths inside) {
    String source =
        track == RunTrack.SERVER
            ? "url: " + inside.remote(project)
            : "path: " + inside.checkout(project);
    String setup =
        project.setup().isEmpty() ? "" : "      setupCommand: [\"" + project.setup() + "\"]\n";
    return """
        %s:
          %s
          baseBranch: origin/main
          codeHost: command
          pipelineCommand: ["./ci.sh", "state", "{sha}"]
          retryCommand: ["./ci.sh", "retry", "{pipeline}"]
          notesCommand: ["./ci.sh", "notes", "{request}"]
    %s\
    """
        .formatted(project.folder(), source, setup);
  }

  private static List<Edit> server(ServerHome.Place place, HomePaths inside) {
    List<Edit> edits = new ArrayList<>();
    edits.add(
        new Edit(
            "  tracker:\\n",
            "  tracker:\n    mode: take\n    workflow: file\n    file: \""
                + inside.tickets()
                + "\"\n    startStatus: open\n"));
    edits.add(new Edit("\\$\\{JAGT_PASSWORD_HASH\\}", "${file:" + inside.passwordHash() + "}"));
    edits.add(new Edit("\\$\\{JAGT_PUBLIC_URL\\}", "http://127.0.0.1:" + place.port()));
    edits.add(new Edit("cookie\\.secure: true", "cookie.secure: false"));
    if (!place.image()) {
      edits.add(new Edit("  platform: linux", ""));
    }
    return edits;
  }

  private static List<Edit> serverDry(HomePaths inside) {
    return List.of(
        new Edit("  claude:\\n", "  claude:\n    command: \"" + inside.session() + "\"\n"),
        new Edit("(?<=    master:\\n      mode: )act", "\"off\""),
        new Edit("(?<=    acceptance:\\n      enabled: )true", "false"));
  }

  private static List<Edit> desktop(HomePaths inside) {
    return List.of(
        new Edit("(?m)^    mode: \"off\".*$", "    mode: take"),
        new Edit("(?m)^    workflow: none\\b.*$", "    workflow: file"),
        new Edit("(?m)^    file: \"\".*$", "    file: \"" + inside.tickets() + "\""),
        new Edit("(?m)^    startStatus: \"\".*$", "    startStatus: open"),
        new Edit("(?m)^  multiplexer: herdr\\b.*$", "  multiplexer: tmux"),
        new Edit(
            "(?m)^    mode: none\\b.*$",
            "    mode: password\n    passwordHash: \"${file:" + inside.passwordHash() + "}\""),
        new Edit("(?<=  usageLimits:\\n    enabled: )true", "false"));
  }

  private static List<Edit> desktopDry(HomePaths inside) {
    return List.of(
        new Edit("(?m)^    command: claude\\b.*$", "    command: \"" + inside.session() + "\""),
        new Edit("(?m)^  roles:\\n", "  roles:\n    master:\n      mode: \"off\"\n"),
        new Edit("(?m)^  startupChecks: true\\b.*$", "  startupChecks: false"));
  }

  private record Edit(String from, String to) {

    String on(String text, String starter) {
      Matcher found = Pattern.compile(from).matcher(text);
      if (!found.find()) {
        throw new StandFailure(starter + " no longer holds " + from);
      }
      return found.replaceFirst(Matcher.quoteReplacement(to));
    }
  }
}
