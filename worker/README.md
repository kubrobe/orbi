# Orbi AI proxy

A small Cloudflare Worker between the Orbi app and the Claude API. The API key lives only here (as a Worker secret), never in the app or the repository. The app can only ask two fixed things: pick a category for a payment, and answer a question about the spending summary it sends.

## Set up (about 10 minutes, once)

1. Create a free Cloudflare account and an API key at console.anthropic.com. In the Anthropic console, set a **monthly spend limit**.
2. In this folder:
   ```
   npm install -g wrangler        # or use npx wrangler
   wrangler login
   wrangler secret put ANTHROPIC_API_KEY   # paste the key
   wrangler secret put ORBI_TOKEN          # paste a long random string (32+ characters)
   wrangler deploy
   ```
3. Wrangler prints the Worker address (`https://orbi-ai.<you>.workers.dev`). In Orbi, open **Settings > AI assistant** and enter that address and the same `ORBI_TOKEN`.
4. Optional: in the Cloudflare dashboard add a rate limiting rule for the Worker (for example 30 requests per minute).

## Safety notes
- Requests without the right token get 401. The token is compared in constant time.
- Bodies are capped at 16 KB; model replies are capped at 400 tokens (chat) and 20 tokens (category).
- A category answer is only ever returned if it exactly matches a name the app sent.
- Nothing is logged or stored by the Worker.

## Tests
`npm test` (Node 20+). No dependencies.
