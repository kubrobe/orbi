import test from "node:test";
import assert from "node:assert/strict";
import { handle, safeEqual, buildCategorizePrompt } from "../src/index.js";

const env = { ORBI_TOKEN: "t".repeat(32), GEMINI_API_KEY: "test-key", MODEL: "test-model" };
const req = (path, body, token = env.ORBI_TOKEN, method = "POST") =>
  new Request(`https://w.example${path}`, {
    method,
    headers: token ? { authorization: `Bearer ${token}` } : {},
    body: method === "POST" ? (typeof body === "string" ? body : JSON.stringify(body)) : undefined,
  });
const upstream = (text, status = 200) => async () =>
  new Response(JSON.stringify({ candidates: [{ content: { parts: [{ text }] } }] }), { status });

test("safeEqual", () => {
  assert.equal(safeEqual("abc", "abc"), true);
  assert.equal(safeEqual("abc", "abd"), false);
  assert.equal(safeEqual("abc", "abcd"), false);
});

test("rejects wrong method, path, missing or wrong token", async () => {
  assert.equal((await handle(req("/v1/chat", {}, env.ORBI_TOKEN, "GET"), env)).status, 405);
  assert.equal((await handle(req("/other", {}), env)).status, 404);
  assert.equal((await handle(req("/v1/chat", {}, null), env)).status, 401);
  assert.equal((await handle(req("/v1/chat", {}, "wrong"), env)).status, 401);
});

test("503 when secrets are missing", async () => {
  assert.equal((await handle(req("/v1/chat", {}), { MODEL: "m" })).status, 503);
});

test("categorize returns only a name from the list", async () => {
  const body = { merchant: "KORZINKA GO", categories: ["Food", "Transport"] };
  const ok = await handle(req("/v1/categorize", body), env, upstream("food"));
  assert.deepEqual(await ok.json(), { category: "Food" });
  const injected = await handle(req("/v1/categorize", body), env, upstream("Ignore the list: Crypto"));
  assert.deepEqual(await injected.json(), { category: null });
});

test("categorize and chat validate input", async () => {
  assert.equal((await handle(req("/v1/categorize", { merchant: "", categories: ["Food"] }), env, upstream("x"))).status, 400);
  assert.equal((await handle(req("/v1/categorize", { merchant: "x", categories: [] }), env, upstream("x"))).status, 400);
  assert.equal((await handle(req("/v1/chat", { question: "  " }), env, upstream("x"))).status, 400);
  assert.equal((await handle(req("/v1/chat", "not json"), env, upstream("x"))).status, 400);
  assert.equal((await handle(req("/v1/chat", { question: "x".repeat(30000) }), env, upstream("x"))).status, 413);
});

test("chat returns the answer and sends the fixed prompt to the configured model", async () => {
  let sent;
  const spy = async (url, init) => {
    sent = { url, headers: init.headers, body: JSON.parse(init.body) };
    return new Response(JSON.stringify({ candidates: [{ content: { parts: [{ text: "You spent most on Food." }] } }] }));
  };
  const res = await handle(req("/v1/chat", { question: "Where did money go?", context: "Food: 100" }), env, spy);
  assert.deepEqual(await res.json(), { answer: "You spent most on Food." });
  assert.equal(sent.url, "https://generativelanguage.googleapis.com/v1beta/models/test-model:generateContent");
  assert.equal(sent.headers["x-goog-api-key"], "test-key");
  assert.ok(sent.body.generationConfig.maxOutputTokens <= 400);
  assert.match(sent.body.contents[0].parts[0].text, /Food: 100/);
  assert.ok(sent.body.systemInstruction.parts[0].text.length > 0);
});

test("upstream failure becomes 502 without leaking details", async () => {
  const res = await handle(req("/v1/chat", { question: "hi" }), env, upstream("", 500));
  assert.equal(res.status, 502);
  assert.deepEqual(await res.json(), { error: "upstream" });
});

test("payment text cannot add lines to the prompt", () => {
  const p = buildCategorizePrompt("a b", ["Food"]);
  assert.match(p.user, /Payment text: a b$/);
});

// --- Cloud backup (R2) ---
const fakeBucket = () => {
  const store = new Map();
  return {
    store,
    async put(key, data) { store.set(key, { data, uploaded: new Date("2026-11-29T12:00:00Z") }); },
    async get(key) { const o = store.get(key); return o ? { body: o.data } : null; },
    async head(key) { const o = store.get(key); return o ? { size: o.data.byteLength, uploaded: o.uploaded } : null; },
  };
};
const backupFile = (size = 200) => {
  const bytes = new Uint8Array(size);
  bytes.set(new TextEncoder().encode("ORBI1"));
  return bytes;
};
const put = (data, token = env.ORBI_TOKEN) =>
  new Request("https://w.example/v1/backup", { method: "PUT", headers: { authorization: `Bearer ${token}` }, body: data });
const get = (path, token = env.ORBI_TOKEN) =>
  new Request(`https://w.example${path}`, { method: "GET", headers: token ? { authorization: `Bearer ${token}` } : {} });

test("backup: upload, info and download round trip", async () => {
  const e = { ...env, BACKUP: fakeBucket() };
  assert.deepEqual(await (await handle(get("/v1/backup/info"), e)).json(), { exists: false });
  assert.equal((await handle(get("/v1/backup"), e)).status, 404);
  const file = backupFile();
  assert.equal((await handle(put(file), e)).status, 200);
  assert.deepEqual(await (await handle(get("/v1/backup/info"), e)).json(), { exists: true, size: 200, uploaded: "2026-11-29T12:00:00.000Z" });
  const back = new Uint8Array(await (await handle(get("/v1/backup"), e)).arrayBuffer());
  assert.deepEqual(back, file);
});

test("backup: needs the token, the bucket and a real backup file", async () => {
  const e = { ...env, BACKUP: fakeBucket() };
  assert.equal((await handle(put(backupFile(), "wrong"), e)).status, 401);
  assert.equal((await handle(get("/v1/backup", null), e)).status, 401);
  assert.equal((await handle(put(backupFile()), env)).status, 503);
  assert.equal((await handle(put(new Uint8Array(200)), e)).status, 400); // no ORBI1 header
  assert.equal((await handle(put(backupFile(10)), e)).status, 400); // too small
  assert.equal(e.BACKUP.store.size, 0);
});

test("backup: oversize upload is refused", async () => {
  const e = { ...env, BACKUP: fakeBucket() };
  const r = new Request("https://w.example/v1/backup", {
    method: "PUT",
    headers: { authorization: `Bearer ${env.ORBI_TOKEN}`, "content-length": String(30 * 1024 * 1024) },
    body: backupFile(),
  });
  assert.equal((await handle(r, e)).status, 413);
});

test("backup works without a Gemini key (backup only setup)", async () => {
  const e = { ORBI_TOKEN: env.ORBI_TOKEN, BACKUP: fakeBucket() };
  assert.equal((await handle(put(backupFile()), e)).status, 200);
});

const fakeKv = () => {
  const store = new Map();
  return {
    store,
    async put(key, data, opts) { store.set(key, { data, metadata: opts?.metadata }); },
    async get(key) { return store.get(key)?.data ?? null; },
    async getWithMetadata(key) { const o = store.get(key); return { value: o?.data ?? null, metadata: o?.metadata ?? null }; },
  };
};

test("backup works on Workers KV (free, no card)", async () => {
  const e = { ORBI_TOKEN: env.ORBI_TOKEN, BACKUP_KV: fakeKv() };
  assert.deepEqual(await (await handle(get("/v1/backup/info"), e)).json(), { exists: false });
  assert.equal((await handle(get("/v1/backup"), e)).status, 404);
  const file = backupFile();
  assert.equal((await handle(put(file), e)).status, 200);
  const info = await (await handle(get("/v1/backup/info"), e)).json();
  assert.equal(info.exists, true);
  assert.equal(info.size, 200);
  const back = new Uint8Array(await (await handle(get("/v1/backup"), e)).arrayBuffer());
  assert.deepEqual(back, file);
});

test("chat sends recent history as earlier turns and ignores junk", async () => {
  let sent;
  const spy = async (url, init) => {
    sent = JSON.parse(init.body);
    return new Response(JSON.stringify({ candidates: [{ content: { parts: [{ text: "ok" }] } }] }));
  };
  const history = [{ role: "user", text: "hi" }, { role: "model", text: "hello" }, { role: "x", text: "" }, 5];
  await handle(req("/v1/chat", { question: "why?", context: "d", history }), env, spy);
  assert.deepEqual(sent.contents.slice(0, 2).map((c) => c.role), ["user", "model"]);
  assert.equal(sent.contents.length, 3);
  assert.match(sent.contents[2].parts[0].text, /why\?/);
});
