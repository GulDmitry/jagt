package dev.jagt.orchestrator.board;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.Route;
import java.util.function.Consumer;
import java.util.regex.Pattern;

final class RoleLogsModel {

  private RoleLogsModel() {}

  static Consumer<Page> serving(String role, String slice) {
    return loading -> {
      stubRoleChip(loading, role);
      stubRoleLog(loading, role, slice);
    };
  }

  private static void stubRoleChip(Page loading, String role) {
    loading.route(
        "**/api/tasks",
        route ->
            route.fulfill(
                new Route.FulfillOptions()
                    .setResponse(route.fetch())
                    .setBody(
                        route
                            .fetch()
                            .text()
                            .replaceFirst(
                                "\"roleLogs\":\\[[^\\]]*\\]", "\"roleLogs\":[\"" + role + "\"]"))));
  }

  private static void stubRoleLog(Page loading, String role, String slice) {
    loading.route(
        Pattern.compile(".*/api/roles/" + role + "/log.*"),
        route ->
            route.fulfill(
                new Route.FulfillOptions().setContentType("application/json").setBody(slice)));
  }
}
