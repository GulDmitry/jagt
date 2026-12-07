package dev.jagt.orchestrator.service.worktree.briefing;

import dev.jagt.orchestrator.service.AutoplanConfig;
import dev.jagt.orchestrator.service.DiagnoseConfig;
import dev.jagt.orchestrator.service.OriginContext;
import dev.jagt.orchestrator.service.VisualizeConfig;
import dev.jagt.orchestrator.task.plan.Artifact;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import java.util.List;
import org.jspecify.annotations.Nullable;

final class BriefingSentences {

  private BriefingSentences() {}

  static String planFirstSentence(@Nullable String mode) {
    return "plan".equalsIgnoreCase(mode)
        ? " PLAN FIRST: the human asked for a plan. Plan before your first edit, as above."
        : "";
  }

  static String judgementSentence(List<String> on) {
    return on.isEmpty()
        ? ""
        : " Your first status report and the one handing back a plan carry `switches`: for each of "
            + String.join(", ", on)
            + " `yes — <why>` or `no — <why>`, whether you judged it needed after reading the"
            + " task.";
  }

  static boolean openedOutside() {
    ActionOrigin origin = OriginContext.current();
    return origin != null && origin.outside();
  }

  static String judgeSentence() {
    return " JUDGE FIRST: a system outside jagt opened this task, so its ticket may be wrong. "
        + "Before your first edit, judge it: clear, consistent with itself and with the code, "
        + "worth doing. Write the verdict at the head of `plan.md` as `verdict: sound` or "
        + "`verdict: unsound — <what is wrong>`, never `no_plan`. Sound: plan as above and report "
        + "PLAN_PENDING. Unsound or unclear: report `outcome=question` naming what is wrong, and "
        + "the plan waits for the human.";
  }

  static String autoplanSentence(AutoplanConfig autoplan) {
    return autoplan.enabledOrDefault()
        ? (" AUTOPLAN is on: before your first edit, plan first if the task changes more than %d"
                + " files, two of its requirements contradict, one contradicts what the code"
                + " guarantees, a term it rests on has no definition, or you would settle unasked"
                + " what changes the code. `plan.md`'s first line and your PLAN_PENDING message:"
                + " `planned first: autoplan is on (agent.autoplan in jagt.yml), <the criterion>`."
                + " If the task meets none of them, report IN_PROGRESS with outcome `no_plan` and"
                + " the reason before your first edit.")
            .formatted(autoplan.filesOrDefault())
        : "";
  }

  static String visualizeSentence(VisualizeConfig visualize) {
    return visualize.enabledOrDefault()
        ? " VISUALIZE is on: while analysing the task, where you decide whether to plan first,"
            + " judge whether it is worth a picture. A two-line bug fix is not. A new or changed"
            + " table, or a call between servers, services or a database, always is, and so is"
            + " logic hard to follow from its code, such as rules that combine or rows and"
            + " columns that shift each other: draw a worked example, its input and its outcome."
            + " If it is, write `"
            + Artifact.VISUAL.fileName()
            + "` in the worktree as part of the plan when you plan first, else before your first"
            + " edit. A frontend change gets an ASCII sketch of each screen, one fenced block per"
            + " screen. A backend change gets Mermaid (class, sequence or ER diagram, in a mermaid"
            + " fence) and markdown tables: an ER diagram draws every reference between the tables,"
            + " a sequence diagram every call between servers, services and the database; no `;` in"
            + " a Mermaid label, where it ends the statement. Pictures over prose. The picture"
            + " repeats the plan and never replaces it: plan.md holds every field, table and"
            + " row too."
        : "";
  }

  static String diagnoseSentence(DiagnoseConfig diagnose) {
    return diagnose.enabledOrDefault()
        ? " DIAGNOSE: a bug is diagnosed from facts before code. Gather the report's evidence"
            + " (error, logs, profile, versions) and a control: the same case working, or failing"
            + " louder for a known cause. A signal is what the broken case shows and the control"
            + " does not. A cause stands only when it fits every fact, each cited; when none"
            + " fits, re-check a fact, then split, merge or combine causes, then read one layer"
            + " down (logs, network, process, kernel). A repro counts only when it shows the"
            + " report's signal."
        : "";
  }
}
