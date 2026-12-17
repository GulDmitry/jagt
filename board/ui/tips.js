const MARGIN = 8;
const NONE = 0;

const tip = Object.assign(document.createElement("div"), {
  hidden: true,
  id: "tip",
});
document.body.append(tip);

/** @type {{ shownFor: Element | null }} */
const state = {
  shownFor: null,
};

/** @param {EventTarget | null} node */
const clipped = (node) => {
  for (let at = node; at instanceof Element; at = at.parentElement) {
    if (getComputedStyle(at).textOverflow === "ellipsis") {
      if (at.scrollWidth > at.clientWidth) {
        return at;
      }
      return null;
    }
  }
  return null;
};

/** @param {Element} node */
const said = (node) => {
  const written = node.getAttribute("data-tip");
  if (written) {
    return written;
  }
  if (clipped(node) === node) {
    return node.textContent;
  }
  return "";
};

export const hideTip = () => {
  tip.hidden = true;
};

/** @param {DOMRect} anchor @param {DOMRect} own @param {number} gap */
const topFor = (anchor, own, gap) => {
  const below = anchor.bottom + gap;
  if (below + own.height < window.innerHeight - MARGIN) {
    return below;
  }
  return Math.max(MARGIN, anchor.top - own.height - gap);
};

/** @param {Element} target */
const place = (target) => {
  const scrolls = tip.scrollHeight > tip.clientHeight;
  tip.classList.toggle("scrolls", scrolls);
  let gap = MARGIN;
  if (scrolls) {
    gap = NONE;
  }
  const anchor = target.getBoundingClientRect();
  const own = tip.getBoundingClientRect();
  const left = Math.min(anchor.left, window.innerWidth - own.width - MARGIN);
  tip.style.left = `${Math.max(MARGIN, left)}px`;
  tip.style.top = `${topFor(anchor, own, gap)}px`;
};

/** @param {Element} target */
const showTip = (target) => {
  (target.closest("dialog[open]") || document.body).append(tip);
  state.shownFor = target;
  tip.textContent = said(target);
  tip.hidden = false;
  tip.scrollTop = NONE;
  place(target);
};

export const hideStaleTip = () => {
  if (!state.shownFor?.isConnected || !said(state.shownFor)) {
    hideTip();
  } else if (!tip.hidden && said(state.shownFor) !== tip.textContent) {
    showTip(state.shownFor);
  }
};

for (const event of ["pointerover", "focusin"]) {
  document.addEventListener(event, (moved) => {
    let from = null;
    if (moved.target instanceof Element) {
      from = moved.target;
    }
    if (from?.closest("#tip")) {
      return;
    }
    const target = from?.closest("[data-tip]") || clipped(moved.target);
    if (target && said(target)) {
      showTip(target);
    } else {
      hideTip();
    }
  });
}
document.addEventListener("pointerdown", hideTip);
window.addEventListener(
  "scroll",
  (scrolled) => {
    if (scrolled.target !== tip) {
      hideTip();
    }
  },
  true,
);
