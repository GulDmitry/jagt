import { api, cause } from "../core/api.js";
import { t } from "../core/i18n.js";
import { when } from "../components/html.js";

/** @param {string | null} windowName */
export const sessionOf = async (windowName) => {
  const names = await api("/api/windows").catch(() => []);
  const name = when(names.includes(windowName), windowName, null);
  try {
    const { Terminal } = await import("./Terminal.js");
    return { Terminal, held: true, name, names };
  } catch (error) {
    return {
      held: true,
      name,
      names,
      shown: t("tabs.unread", { cause: cause(error) }),
    };
  }
};
