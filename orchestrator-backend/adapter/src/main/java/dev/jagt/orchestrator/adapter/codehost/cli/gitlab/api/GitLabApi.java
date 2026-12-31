package dev.jagt.orchestrator.adapter.codehost.cli.gitlab.api;

import dev.jagt.orchestrator.adapter.codehost.cli.HostAddress;
import dev.jagt.orchestrator.port.codehost.RequestDraft;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** The {@code glab api} command of one project's endpoint. */
public final class GitLabApi {

  private GitLabApi() {}

  public static List<String> api(HostAddress address, String path) {
    return List.of("api", "--hostname", address.hostname(), "projects/" + encoded(address) + path);
  }

  public static List<String> api(HostAddress address, String flag, String method, String path) {
    return List.of(
        "api",
        "--hostname",
        address.hostname(),
        flag,
        method,
        "projects/" + encoded(address) + path);
  }

  public static List<String> failedJobsOf(HostAddress pipeline) {
    return api(pipeline, "/pipelines/" + pipeline.id() + "/jobs?scope[]=failed&per_page=100");
  }

  public static List<String> openRequestsOf(HostAddress address, String branch) {
    return api(
        address,
        "/merge_requests?state=opened&per_page=1&source_branch="
            + URLEncoder.encode(branch, StandardCharsets.UTF_8));
  }

  public static List<String> createRequest(HostAddress address, RequestDraft draft) {
    List<String> command = new ArrayList<>(api(address, "-X", "POST", "/merge_requests"));
    command.addAll(
        List.of(
            "-f",
            "source_branch=" + draft.branch(),
            "-f",
            "target_branch=" + draft.target(),
            "-f",
            "title=" + draft.title(),
            "-f",
            "description=" + draft.description()));
    if (!draft.labels().isEmpty()) {
      command.addAll(List.of("-f", "labels=" + String.join(",", draft.labels())));
    }
    return command;
  }

  private static String encoded(HostAddress address) {
    return URLEncoder.encode(address.project(), StandardCharsets.UTF_8);
  }
}
