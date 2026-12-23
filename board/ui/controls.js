import * as filters from "./filters.js";
import { onBarClick } from "./phasebar.js";
import { onClick } from "./clicks.js";
import { render } from "./render.js";
import { run } from "./act.js";

const REFRESH_MS = 15000;

onClick({ action: run, repaint: render });
onBarClick(render);
filters.onChange(render);
/** @type {HTMLElement} */ (document.getElementById("waiting")).onclick =
  () => {
    filters.showMine();
    render();
  };
setInterval(render, REFRESH_MS);
