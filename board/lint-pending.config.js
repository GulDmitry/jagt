import list from "./lint-pending.json" with { type: "json" };

/** @param {string} extension */
export const pending = (extension) =>
  list.directories.map((directory) =>
    directory === "." ? `*.${extension}` : `${directory}/**/*.${extension}`,
  );
