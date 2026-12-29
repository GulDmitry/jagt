import { postReplies, refusal } from "../core/api.js";

/** @typedef {{ note: string, author: string, reply: string }} Draft */
/** @typedef {{ target: { value: string, checked: boolean } }} Typed */

const edits = new Map();
const ticked = new Set();

/** @param {string} task @param {Draft} block */
const keyOf = (task, block) => `${task}|${block.note}|${block.reply}`;

/** @param {string} key @param {boolean} on */
const mark = (key, on) => {
  if (on) {
    ticked.add(key);
  } else {
    ticked.delete(key);
  }
};

/** @param {{ id: string, draftedBlocks?: Draft[] }} task */
const boxesOf = (task) =>
  (task.draftedBlocks ?? []).map((block) => {
    const key = keyOf(task.id, block);
    const text = edits.get(key) ?? block.reply;
    return {
      ...block,
      key,
      pickable: Boolean(text.trim()),
      text,
      ticked: ticked.has(key),
    };
  });

/**
 * The Drafted review tab's boxes for one task; an edit and a tick live here until posted.
 * @param {{ id: string, draftedBlocks?: Draft[] }} task
 * @param {{ repaint: () => void, announce: (message: string) => void }} hooks
 */
export const model = (task, { announce, repaint }) => {
  const boxes = boxesOf(task);
  const open = boxes.filter((box) => box.pickable);
  const picked = open.filter((box) => box.ticked);
  /** @param {(typed: Typed) => void} act */
  const then = (act) => (/** @type {Typed} */ typed) => {
    act(typed);
    repaint();
  };
  return {
    all: Boolean(open.length) && picked.length === open.length,
    boxes,
    edit: (/** @type {(typeof boxes)[0]} */ box) =>
      then(({ target }) => edits.set(box.key, target.value)),
    post: () => {
      if (!picked.length) {
        return Promise.resolve();
      }
      picked.forEach((box) => mark(box.key, false));
      repaint();
      return postReplies(
        task.id,
        Object.fromEntries(picked.map((box) => [box.note, box.text])),
      )
        .then(
          ({ message }) => announce(message),
          (error) => {
            picked.forEach((box) => mark(box.key, true));
            announce(refusal(error));
          },
        )
        .finally(repaint);
    },
    some: Boolean(picked.length),
    tick: (/** @type {(typeof boxes)[0]} */ box) =>
      then(({ target }) => mark(box.key, target.checked)),
    tickAll: then(({ target }) =>
      open.forEach((box) => mark(box.key, target.checked)),
    ),
  };
};
