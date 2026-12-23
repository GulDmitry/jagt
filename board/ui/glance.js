import * as badge from "./badge.js";

const icon = /** @type {HTMLLinkElement | null} */ (
  document.querySelector('link[rel=icon][type="image/svg+xml"]')
);
const source = icon?.getAttribute("href");
/** @type {{ drawn: string | null, svg: string | null }} */
const state = {
  drawn: null,
  svg: null,
};

/** @param {string} name */
const token = (name) =>
  getComputedStyle(document.documentElement).getPropertyValue(name).trim();

/** @param {string} href */
const point = (href) => {
  if (icon) {
    icon.href = href;
  }
};

/** @param {string} address */
const svgOf = (address) => {
  if (state.svg) {
    return Promise.resolve(state.svg);
  }
  return fetch(address)
    .then((response) => response.text())
    .then((text) => {
      state.svg = text;
      return text;
    })
    .catch(() => null);
};

/** @param {string} colour */
const dot = async (colour) => {
  if (!source) {
    return;
  }
  if (!colour) {
    point(source);
    return;
  }
  const svg = await svgOf(source);
  if (!svg || colour !== state.drawn) {
    return;
  }
  const marked = svg.replace(
    "</svg>",
    `<circle cx="25" cy="7" r="6.5" fill="${colour}" stroke="${token("--panel")}" stroke-width="2"/></svg>`,
  );
  point(`data:image/svg+xml,${encodeURIComponent(marked)}`);
};

/**
 * @param {boolean} broken
 * @param {number} waiting
 */
const signal = (broken, waiting) => {
  if (broken) {
    return token("--danger");
  }
  if (waiting) {
    return token("--you");
  }
  return "";
};

/** @param {{ waiting: number, broken: boolean }} counts */
export const render = ({ waiting, broken }) => {
  badge.show(waiting);
  if (waiting) {
    document.title = `(${waiting}) jagt`;
  } else {
    document.title = "jagt";
  }
  const colour = signal(broken, waiting);
  if (colour === state.drawn) {
    return;
  }
  state.drawn = colour;
  dot(colour);
};
