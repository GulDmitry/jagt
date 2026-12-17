package dev.jagt.orchestrator.adapter.codehost.cli.gitlab;

import dev.jagt.orchestrator.adapter.codehost.cli.HostAddress;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** The {@code glab api} command of one project's endpoint. */
final class GitLabApi {

  private GitLabApi() {}

  static List<String> api(HostAddress address, String path) {
    return List.of("api", "--hostname", address.hostname(), "projects/" + encoded(address) + path);
  }

  static List<String> api(HostAddress address, String flag, String method, String path) {
    return List.of(
        "api",
        "--hostname",
        address.hostname(),
        flag,
        method,
        "projects/" + encoded(address) + path);
  }

  static String encoded(HostAddress address) {
    return URLEncoder.encode(address.project(), StandardCharsets.UTF_8);
  }
}
