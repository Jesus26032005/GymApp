import { assertEquals, assertRejects } from "jsr:@std/assert@1";
import { removeUserFiles, type StorageLike } from "./files.ts";

/** Storage falso: árbol de carpetas en memoria, con paginación como la API real. */
function fakeStorage(tree: Record<string, string[]>, failRemove = false) {
  const removed: string[] = [];
  const client: StorageLike = {
    storage: {
      from: () => ({
        list: (prefix, { limit, offset }) => {
          const entries = (tree[prefix] ?? []).map((name) => ({ name: name.replace(/\/$/, ""), id: name.endsWith("/") ? null : "file" }));
          return Promise.resolve({ data: entries.slice(offset, offset + limit), error: null });
        },
        remove: (paths) => {
          if (failRemove) return Promise.resolve({ error: { message: "denegado" } });
          removed.push(...paths);
          return Promise.resolve({ error: null });
        },
      }),
    },
  };
  return { client, removed };
}

Deno.test("borra todos los archivos de las subcarpetas de la persona", async () => {
  const { client, removed } = fakeStorage({
    "u1": ["w1/", "w2/"],
    "u1/w1": ["a.webp", "a_thumb.webp"],
    "u1/w2": ["b.mp4"],
    "u2": ["w9/"],
    "u2/w9": ["ajeno.webp"],
  });
  assertEquals(await removeUserFiles(client, "u1"), 3);
  assertEquals(removed.sort(), ["u1/w1/a.webp", "u1/w1/a_thumb.webp", "u1/w2/b.mp4"]);
});

Deno.test("recorre más de una página y borra por lotes", async () => {
  const many = Array.from({ length: 2500 }, (_, i) => `f${i}.webp`);
  const { client, removed } = fakeStorage({ "u1": ["w/"], "u1/w": many });
  assertEquals(await removeUserFiles(client, "u1"), 2500);
  assertEquals(new Set(removed).size, 2500);
});

Deno.test("sin archivos no hace nada", async () => {
  const { client } = fakeStorage({});
  assertEquals(await removeUserFiles(client, "u1"), 0);
});

Deno.test("si Storage falla, falla antes de borrar la cuenta", async () => {
  const { client } = fakeStorage({ "u1": ["x.webp"] }, true);
  await assertRejects(() => removeUserFiles(client, "u1"), Error, "denegado");
});
