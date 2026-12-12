import * as menu from "./menu.js";
import { judge, refreshSuggestions } from "./verdict.js";
import { refresh } from "./refresh.js";
import { refreshVerbs } from "./refreshverbs.js";
import { render } from "./render.js";

export const loadVerbs = async () => {
  await refreshVerbs();
  refreshSuggestions();
  judge();
  menu.render();
  render();
};

export const readBoard = () => refresh().then(judge);
