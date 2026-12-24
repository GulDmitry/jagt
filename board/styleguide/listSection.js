import { MOMENT, cards } from "./cards.js";
import { TaskList, grouped } from "../components/TaskList.js";
import { Pane } from "../components/Pane.js";
import { State } from "./State.js";
import { html } from "../components/html.js";

const DRAFTED = [
  "1 · FIXED · Renamed the helper.",
  "  > why is this public?",
  "2 · QUESTION · Is the cap per project? https://example.com/ABC-42.",
  "3 · PUSHED BACK · The ring forbids it.",
].join("\n");

const keys =
  "j k walk · ↵ open · n next yours · f focus · t new task · / filter · ⌘K command";
const tasks = cards.map(({ props }) => props.task);
const [overview, session] = cards.map(({ props }) => props);
const [first, second] = tasks;
const firstTwo = [first, second];
/** @param {import("../core/store.js").Task} task */
const changed = (task) => task.alias === "a3";

export const listSection = html`<section aria-label="Task list">
  <h2>Task list</h2>
  <main>
    <${State} name="one project: yours first, a3 changed since it was opened, a4 selected">
      <${TaskList} groups=${grouped(tasks, false)} selected="ABC-70" changed=${changed} now=${MOMENT}/></${State}>
    <${State} name="the keys line under the list"><${TaskList} groups=${grouped(firstTwo, false)} selected="ABC-42"
      changed=${() => false} now=${MOMENT} keys=${keys}/></${State}>
    <${State} name="a row with no row verb"><${TaskList} groups=${grouped([{ ...second, actions: [] }], false)}
      selected="ABC-51" changed=${() => false} now=${MOMENT}/></${State}>
    <${State} name="a row whose agent works ends in its last screen line"><${TaskList}
      groups=${grouped([{ ...first, activity: "› npm test — 3 passed, 1 failed" }], false)}
      selected="ABC-42" changed=${() => false} now=${MOMENT}/></${State}>
    <${State} name="several projects"><${TaskList} groups=${grouped(tasks, true)} selected="ABC-42"
      changed=${() => false} now=${MOMENT}/></${State}>
    <${State} name="the shelf: a closed group at the list's end, its head wearing the mark of a shelved task that asks"><${TaskList}
      groups=${grouped([first, { ...second, shelved: true }], false)} selected="ABC-42" changed=${() => false} now=${MOMENT}/></${State}>
    <${State} name="the open task, overview"><${Pane} card=${overview} tab="overview" shown=${null}/></${State}>
    <${State} name="the open task, its session"><${Pane} card=${session} tab="session"
      shown=${{ held: true, shown: "› npm test\n  ✗ restores the stored mode on load" }}/></${State}>
    <${State} name="the open task, its session has no window"><${Pane} card=${session} tab="session"
      shown=${{ held: false, shown: "" }}/></${State}>
    <${State} name="the open task, its session shows a blank screen"><${Pane} card=${session} tab="session"
      shown=${{ held: true, shown: "" }}/></${State}>
    <${State} name="a round drafted: two blocks, a quote, the three verdicts"><${Pane} card=${{
      ...session,
      offers: [{ hint: "the drafted answers", id: "replies", part: "round" }],
    }} tab="round" shown=${DRAFTED}/></${State}>
    <${State} name="the open task, a round not drafted"><${Pane} card=${session} tab="round" shown=${null}/></${State}>
  </main>
</section>`;
