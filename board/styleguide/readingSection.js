import { Pane } from "../components/Pane.js";
import { State } from "./State.js";
import { cards } from "./cards.js";
import { html } from "../components/html.js";
import { model } from "../ui/picks.js";

const [question, session] = cards.map(({ props }) => props);
const ASKED = {
  ...question,
  task: {
    ...question.task,
    asking: true,
    options: ["3", "5"],
    pick: "5",
  },
};
const PLAN = {
  html: '<p>Retry twice, then stop.</p><div class="mermaid">graph LR; retry --&gt; stop</div>',
  name: "plan.md",
  names: ["plan.md", "notes.md"],
};

const DIFF = [
  {
    base: "origin/main",
    diff: "@@ -1,2 +1,2 @@\n-const retries = 3;\n+const retries = 2;\n export { retries };",
    project: "alpha",
  },
];

const NOTHING = () => null;
const DRAFTS = model(
  {
    draftedBlocks: [
      { author: "ana", note: "11", reply: "Renamed it." },
      { author: "review-bot", note: "12", reply: "" },
    ],
    id: "styleguide",
  },
  { announce: NOTHING, repaint: NOTHING },
);
const ROUND = {
  ...session,
  drafts: DRAFTS,
  offers: [{ part: "round" }],
};

export const readingSection = html`<section aria-label="Reading">
  <h2>Reading</h2>
  <main>
    <${State} name="the open task waiting on an answer: the message line under the question, the offered answers as chips, the pick filled"><${Pane}
      card=${ASKED} tab="overview" shown=${null}/></${State}>
    <${State} name="the open task, its drafted replies: a box and a checkbox per block, an emptied box with no checkbox, select-all, Post selected"><${Pane}
      card=${ROUND} tab="round" shown=${"Nothing else is drafted."}/></${State}>
    <${State} name="the open task, its documents: two to choose from, a diagram not drawn yet"><${Pane}
      card=${session} tab="artifacts" shown=${PLAN}/></${State}>
    <${State} name="the open task, its diff: a line removed, a line added"><${Pane}
      card=${session} tab="diff" shown=${DIFF}/></${State}>
    <${State} name="the open task, the agent's last screen line under the overview"><${Pane}
      card=${session} tab="overview" shown=${null} peek=${{ held: true, line: "› npm test" }}/></${State}>
  </main>
</section>`;
