import { make, span } from "../core/dom.js";
import { cardRows } from "./legend/card.js";
import { pageRows } from "./legend/page.js";
import { t } from "../core/i18n.js";

export const node = () =>
  make(
    "div",
    "legend",
    "",
    span("legend-head", t("legend.head")),
    ...[...cardRows(), ...pageRows()].flatMap(({ key, samples }) => {
      const sample = Object.assign(make("div", "legend-key", "", ...samples), {
        inert: true,
      });
      return [sample, span("legend-says", t(`legend.row.${key}`))];
    }),
  );
