package dev.jagt.orchestrator.adapter.codehost.notes.gitlab;

import dev.jagt.orchestrator.adapter.codehost.cli.HostAddress;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** The {@code glab} commands that read and post a request's notes. */
final class GitLabNoteCommands {

  static final String MARKER = "/merge_requests/";

  private GitLabNoteCommands() {}

  static List<String> api(HostAddress address, String path) {
    return List.of(
        "api",
        "--hostname",
        address.hostname(),
        "projects/" + URLEncoder.encode(address.project(), StandardCharsets.UTF_8) + path);
  }

  static List<String> discussions(HostAddress address) {
    return api(address, MARKER + address.id() + "/discussions?per_page=100");
  }
}
