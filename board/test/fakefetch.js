import { mock } from "node:test";

/** @param {Record<string, object>} files */
export const serveFiles = (files) =>
  mock.method(globalThis, "fetch", (/** @type {string} */ url) => {
    if (url in files) {
      return Promise.resolve(new Response(JSON.stringify(files[url])));
    }
    return Promise.resolve(new Response("", { status: 404 }));
  });
