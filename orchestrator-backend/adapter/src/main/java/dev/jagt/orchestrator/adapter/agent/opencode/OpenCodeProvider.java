package dev.jagt.orchestrator.adapter.agent.opencode;

import tools.jackson.databind.node.ObjectNode;

public final class OpenCodeProvider {

  private OpenCodeProvider() {}

  static void write(ObjectNode root, OpenCodeProperties opencode) {
    if (opencode.hasEndpoint()) {
      write(root, opencode.endpoint(), opencode.model(), opencode.apiKeyEnv());
    }
  }

  public static void write(ObjectNode root, String endpoint, String model, String apiKeyEnv) {
    ObjectNode local = root.putObject("provider").putObject("local");
    local.put("npm", "@ai-sdk/openai-compatible");
    local.put("name", "local");
    ObjectNode options = local.putObject("options").put("baseURL", endpoint);
    if (!apiKeyEnv.isEmpty()) {
      // Substituted when the config is read, so the key itself never lands in a file.
      options.put("apiKey", "{env:" + apiKeyEnv + "}");
    }
    local.putObject("models").putObject(model);
    root.put("model", "local/" + model);
  }
}
