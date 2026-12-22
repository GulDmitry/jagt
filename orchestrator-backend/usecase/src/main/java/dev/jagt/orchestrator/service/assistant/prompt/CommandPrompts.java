package dev.jagt.orchestrator.service.assistant.prompt;

import dev.jagt.orchestrator.port.assistant.CommandAssistant.Menu;

/** The words each command read is asked in. */
public final class CommandPrompts {

  private static final int REQUEST_MAX = 2000;

  private CommandPrompts() {}

  public static String map(String text, Menu menu) {
    return """
    <role>You map one operator request onto EXACTLY ONE command of the tool below.</role>
    <request>%s</request>
    <tool>
    %s
    </tool>
    <rules>
    - command: the command word. task: the task it applies to, its id or alias copied verbatim from the \
    list, never invented. ticket: the ticket reference for `do`, the request URL for `resume`. reason: \
    why, in a few words.
    - Leave a field as an empty string when it does not apply. `do` and `resume` name no task.
    - If the request does not clearly match one command and, where it acts on one, one task, answer \
    command="none" and put the ambiguity in reason. Do NOT guess between two tasks: ambiguity is a `none`.
    </rules>
    <examples>
    Tasks ABC-5 (alias s1, search filters) and ABC-6 (alias s2, search ranking); request "the search \
    filters work can go out for review": command=ship, task=ABC-5.
    Same tasks; request "restart the search agent": command=none, reason="two search tasks fit".
    </examples>
    Respond directly.\
    """
        .formatted(text, menu.prompt());
  }

  public static String branchName(String request) {
    return """
    <role>You name the git branch of one task from the request that opened it.</role>
    <request>%s</request>
    <rules>
    - words: at most four lowercase words saying what the work changes, never the request's \
    opening complaint or context.
    </rules>
    <examples>
    Request "the linter was updated and there are a lot of new warnings, please fix them": \
    words="upgrade linter".
    </examples>
    Respond directly.\
    """
        .formatted(request.length() <= REQUEST_MAX ? request : request.substring(0, REQUEST_MAX));
  }
}
