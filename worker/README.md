# Orbi AI proxy

A small Cloudflare Worker between the Orbi app and Google's Gemini API (free tier, no payment needed). It can also keep one password-encrypted Orbi backup file in Cloudflare storage. The API key lives only here (as a Worker secret), never in the app or the repository. The app can only ask two fixed things: pick a category for a payment, and answer a question about the spending summary it sends.

## Cost: zero
- **Gemini**: free key from Google AI Studio, no card. The free tier has per-minute and per-day request limits; Orbi sends only a few small requests, so that is plenty. When a limit is hit the app just gets "AI unavailable" until it resets (daily limits reset at midnight Pacific time). See your exact limits at https://aistudio.google.com/rate-limit
- **Cloudflare Workers**: free plan (100,000 requests/day).
- **Backup storage**: Workers KV, free plan, no card (1 GB, up to 25 MB per file, 1,000 writes/day). R2 also works but Cloudflare asks for a payment card to turn it on.

## Privacy: read this
Google's free tier is "unpaid service": Google may use what you send to improve its products, and humans may review it. Orbi keeps this small: by default only category totals leave the phone (no notes, no payment texts beyond the single payment being categorized). Turn on "share notes and amounts" in Settings only if you accept that. If this worries you, leave AI off; everything else in Orbi works without it. (A paid/billing-enabled Google project is not used for training, but that costs money.)

## Set up (about 10 minutes, once)
1. Free Gemini key: open https://aistudio.google.com/apikey (works on a phone), sign in with a Google account, tap **Create API key**, copy it. Do not enable billing.
2. Free Cloudflare account at https://dash.cloudflare.com/sign-up (no card).
3. On a computer with Node 20+, in this `worker/` folder:
   ```
   npx wrangler login
   npx wrangler kv namespace create orbi-backup     # prints an id; paste it into wrangler.toml and uncomment the [[kv_namespaces]] lines
   npx wrangler secret put GEMINI_API_KEY           # paste the key from step 1
   npx wrangler secret put ORBI_TOKEN               # paste a long random string (32+ characters)
   npx wrangler deploy
   ```
4. Wrangler prints the Worker address (`https://orbi-ai.<you>.workers.dev`). In Orbi, open **Settings > AI assistant** and enter that address and the same `ORBI_TOKEN`.
5. Optional: in the Cloudflare dashboard add a rate limiting rule for the Worker (for example 30 requests per minute).

To change the model, edit `MODEL` in `wrangler.toml` and run `npx wrangler deploy` again.

## Safety notes
- Requests without the right token get 401. The token is compared in constant time.
- Bodies are capped at 16 KB; model replies are capped at 400 tokens (chat) and 20 tokens (category).
- A category answer is only ever returned if it exactly matches a name the app sent.
- Cloud backup: only a file that starts with the Orbi backup header is accepted (max 25 MB), and only one file is kept (a new upload replaces the old one). The file is encrypted on the phone with your backup password before it is sent, so neither Cloudflare nor the Worker can read it. Forget the password and it can't be opened.
- Nothing is logged by the Worker.

## Tests
`npm test` (Node 20+). No dependencies.
