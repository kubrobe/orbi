import test from "node:test";
import assert from "node:assert/strict";
import { handle, safeEqual, buildCategorizePrompt } from "../src/index.js";

const env = { ORBI_TOKEN: "t".repeat(32), ANTHROPIC_API_KEY: "test-key", MODEL: "test-model" };
const req = (path, body, token = env.ORBI_TOKEN, method = "POST") =>
  new Request(`https://w.example${path}`, {
    method,
    headers: token ? { authorization: `Bearer ${token}` } : {},
    body: method === "POST" ? (typeof body === "string" ? body : JSON.stringify(body)) : undefined,
  });
const upstream = (text, status = 200) => async () =>
  new Response(JSON.stringify({ content: [{ type: "text", text }] }), { status });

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
  assert.equal((await handle(req("/v1/chat", { question: "x".repeat(20000) }), env, upstream("x"))).status, 413);
});

test("chat returns the answer and sends the fixed prompt to the configured model", async () => {
  let sent;
  const spy = async (url, init) => {
    sent = { url, headers: init.headers, body: JSON.parse(init.body) };
    return new Response(JSON.stringify({ content: [{ type: "text", text: "You spent most on Food." }] }));
  };
  const res = await handle(req("/v1/chat", { question: "Where did money go?", context: "Food: 100" }), env, spy);
  assert.deepEqual(await res.json(), { answer: "You spent most on Food." });
  assert.equal(sent.url, "https://api.anthropic.com/v1/messages");
  assert.equal(sent.headers["x-api-key"], "test-key");
  assert.equal(sent.body.model, "test-model");
  assert.ok(sent.body.max_tokens <= 400);
  assert.match(sent.body.messages[0].content, /Food: 100/);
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
