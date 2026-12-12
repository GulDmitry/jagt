import { cause } from "../core/api.js";

/**
 * @template T
 * @param {() => Promise<T>} read
 * @param {(data: T) => void} paint
 * @returns {Promise<{ key: "refresh.backend" | "refresh.render", cause: string } | null>}
 */
export const readThenPaint = (read, paint) =>
  Promise.resolve()
    .then(read)
    .then(
      (data) => {
        try {
          paint(data);
          return null;
        } catch (error) {
          return { cause: cause(error), key: "refresh.render" };
        }
      },
      (error) => ({ cause: cause(error), key: "refresh.backend" }),
    );
