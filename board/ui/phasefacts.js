import { t } from "../core/i18n.js";

/** @param {number} held @param {number} showing @param {number} on @param {boolean} logStands */
export const emptyFacts = (held, showing, on, logStands) => ({
  emptyHidden: Boolean(held) || logStands,
  filtered: t("header.filtered", { held, on }),
  filteredHidden: !(held && !showing),
});

/**
 * @param {{ id: string, label: string }[]} phases
 * @param {import("../core/store.js").Task[]} perPhase
 * @param {(phase: string) => boolean} holds
 */
export const segments = (phases, perPhase, holds) =>
  phases.map(({ id, label }) => {
    const rows = perPhase.filter((task) => task.phase === id);
    const held = rows.length;
    const pressed = holds(id);
    const toggle = t(
      ["header.phase.on", "header.phase.off"][Number(Boolean(pressed))],
      { label },
    );
    const statuses = [...new Set(rows.map((task) => task.statusLabel))];
    return {
      className: ["phase empty", "phase"][Number(Boolean(held))],
      held,
      label,
      phase: id,
      pressed,
      tip: [
        toggle,
        ...statuses.map((status) => t("header.phase.status", { status })),
      ].join("\n"),
    };
  });

/** @param {boolean} byAlias */
export const orderFacts = (byAlias) => ({
  label: t(
    ["header.order.added", "header.order.alias"][Number(Boolean(byAlias))],
  ),
  tip: t(
    ["header.order.alias.tip", "header.order.added.tip"][
      Number(Boolean(byAlias))
    ],
  ),
});

/** @param {number} count */
export const clearLabel = (count) =>
  t("header.clear", Object.fromEntries([["n", count]]));
