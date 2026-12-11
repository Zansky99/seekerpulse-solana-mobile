# ◎ SeekerPulse — Solana pocket companion for Seeker

**Your Solana market, in your pocket: live pulse, trending pools, a pre-buy
token check, wallet snapshot, and price alerts — as a native Android app
built for the Solana Seeker phone and the Solana dApp Store.**

SeekerPulse is for Seeker owners who check Solana from their phone all day
but don't want five apps and a browser tab to answer three questions:
*What is SOL doing? What's moving on DEXes right now? Is this token someone
just shilled me safe to touch?* One thumb-friendly app answers all three
from live CoinGecko data, watches your price alerts in the background, and
hands off to your Seed Vault wallet via `solana:` deep links when you want
to act. No account, no custody, no WebView — every screen is native
Android (pure Java, zero third-party dependencies, 37 KB APK).

Built for the **CoinGecko API × Superteam "Long Tail" Hackathon — Seeker
Mobile Apps track**, December 2026.

| Pulse | Trending pools | Token check | Alerts |
|---|---|---|---|
| ![Pulse](docs/pulse.png) | ![Trending](docs/trending.png) | ![Token check](docs/token-check.png) | ![Alerts](docs/alerts.png) |

*Screens rendered with live CoinGecko data captured 11 Dec 2026 (SOL
$57.50); see `examples/sample-live.json` for the raw live-check output.*

## What it does

1. **Pulse** — SOL hero price with 24h/7d change, market cap, and a 7-day
   sparkline drawn natively on Canvas, plus a Solana-ecosystem watchlist
   (JUP, BONK, WIF, PYTH, RAY). Tap any token to set a price alert.
2. **Trending** — Solana DEX pools ranked by CoinGecko onchain activity
   (trending + new pools): liquidity, 24h volume, 24h change. Tap a pool
   to jump straight into its token check.
3. **Pre-buy token check** — paste a mint address, scan a QR code, share
   an address into the app, or open a `solana:` link: SeekerPulse pulls
   CoinGecko token info (GT Score, holder count, top-10 concentration,
   mint & freeze authority) and top-pool liquidity, then computes its own
   on-device verdict — **STEADY / CAUTION / RISKY** — with the reasons in
   plain language. One tap to Solscan or your wallet.
4. **Wallet snapshot** — read-only: paste any Solana wallet to see total
   value and top holdings by value (CoinGecko wallet balances),
   cross-checked against Solana RPC (`getBalance`, `getSlot`).
   "Open in wallet" fires a `solana:` deep link, which on Seeker routes
   to the Seed Vault wallet.
5. **Price alerts** — above/below USD thresholds for watchlist coins or
   any mint. `AlarmManager` wakes the app every ~15 minutes, checks live
   CoinGecko prices in the background, and posts a notification once when
   your threshold is crossed (then disables itself — no spam).

Your CoinGecko API key is entered once in Settings and stored only in
on-device `SharedPreferences`; it is sent only to
`pro-api.coingecko.com`. Without a key the app still opens and shows a
clearly-labelled sample snapshot so the UI can be explored.

## Build & install

Requirements: **JDK 17+** and the **Android SDK** (platform 34 +
build-tools 34, e.g. via Android Studio or `sdkmanager`). No Gradle and
no AndroidX are needed — the app is pure Java against `android.jar`, and
`build-apk.sh` drives `aapt2`/`javac`/`d8`/`zipalign`/`apksigner`
directly. The same source tree also opens in Android Studio as a plain
Java app module (`app/src/main/java`, `app/src/main/res`,
`app/src/main/AndroidManifest.xml`).

```bash
git clone https://github.com/Zansky99/seekerpulse-solana-mobile.git
cd seekerpulse-solana-mobile
export JAVA_HOME=/path/to/jdk-17
export ANDROID_HOME=/path/to/android-sdk
./build-apk.sh                 # -> seekerpulse.apk (signed, ~37 KB)
adb install -r seekerpulse.apk # Seeker or any Android 8+ phone
```

Then open SeekerPulse, tap **⚙ Key**, and paste your CoinGecko Pro /
Analyst API key. That's it — Pulse loads live.

**No phone handy?** `tools/live_check.py` runs the exact endpoints the
app uses from your desktop and prints what each screen would show:

```bash
export COINGECKO_API_KEY=<your key>   # see .env.example
python3 tools/live_check.py                                   # BONK check
python3 tools/live_check.py <mint> <wallet>                   # + wallet
```

**Tests** (pure-logic unit tests on the desktop JVM, no Android needed):

```bash
javac -encoding UTF-8 -d /tmp/sp-test app/src/main/java/app/seekerpulse/Core.java tests/CoreTest.java
java -cp /tmp/sp-test CoreTest    # 17 tests
```

## How CoinGecko API is used

CoinGecko is the entire data engine — every number on every screen comes
from the Pro API (`https://pro-api.coingecko.com/api/v3`, header
`x-cg-pro-api-key`, key user-supplied and stored on-device only):

| Endpoint | What it powers |
|---|---|
| `GET /coins/markets?vs_currency=usd&ids=solana,jupiter-exchange-solana,bonk,dogwifcoin,pyth-network,raydium&sparkline=true&price_change_percentage=24h,7d` | **Pulse**: SOL hero price, 24h/7d change, market cap, the 168-point 7-day sparkline, and the full watchlist |
| `GET /onchain/networks/solana/trending_pools` · `/new_pools` | **Trending**: pool name, liquidity (`reserve_in_usd`), 24h volume and change, DEX id; tapping a pool resolves its base-token mint for Token Check |
| `GET /onchain/networks/solana/tokens/{mint}/info` | **Token Check**: GT Score, holder count + top-10 concentration, mint authority, freeze authority |
| `GET /onchain/networks/solana/tokens/{mint}?include=top_pools` | **Token Check**: price, FDV, 24h volume, top-pool liquidity feeding the verdict |
| `GET /onchain/wallets/{address}/balances?networks=solana` | **Wallet**: total value, holding count, top holdings by USD value |
| `GET /simple/price?ids={id}&vs_currencies=usd` | **Alerts**: background price checks for watchlist coins |
| `GET /onchain/simple/networks/solana/token_price/{mint}` | **Alerts**: background price checks for arbitrary mints |

The STEADY/CAUTION/RISKY verdict is **SeekerPulse's own on-device
computation** from those CoinGecko inputs (authority flags, concentration,
liquidity, GT Score, holder count) — the app labels it as such in the UI;
it is not a CoinGecko field. Attribution ("Data by CoinGecko API") is shown
on every screen and in alert notifications.

Live example (11 Dec 2026): Pulse showed SOL $57.50 (−5.58% 24h); Token
Check on BONK returned GT Score 59, 1,015,527 holders, top-10 40.4%,
both authorities renounced, top-pool liquidity $180,442 → verdict STEADY.
Raw output: [`examples/sample-live.json`](examples/sample-live.json).

## How Solana is used

- **Solana onchain data** — trending/new DEX pools, token info, holder
  distribution, and wallet balances for the `solana` network via
  CoinGecko's onchain API (above).
- **Solana mainnet JSON-RPC** (configurable, default
  `api.mainnet-beta.solana.com`): `getBalance` cross-checks the wallet's
  SOL balance against CoinGecko's valuation, `getSlot` proves chain
  liveness on the Wallet screen.
- **Seeker / Seed Vault handoff** — "Open in wallet" fires `solana:`
  deep links, which on Seeker route to the Seed Vault wallet; the app
  itself never holds keys and never signs.
- **Mobile-native entry points** — the manifest registers `solana:` VIEW
  intents (QR scans / other dApps open Token Check), `ACTION_SEND`
  text sharing (share a mint from X/Telegram straight into a check),
  ZXing QR-scan intent, background `AlarmManager` alert checks, and
  Android notifications. Built as a standard signed APK for the
  **Solana dApp Store** (min SDK 26, target SDK 34).
- **Address handling from scratch** — base58 validation and address
  extraction from `solana:` URIs / Solscan URLs / shared text are
  implemented in pure Java (`Core.java`) and unit-tested.

## Project layout

```
app/src/main/java/app/seekerpulse/
  MainActivity.java    all five native screens (Pulse/Trending/Check/Wallet/Alerts)
  Api.java             CoinGecko Pro API + Solana RPC client
  Core.java            pure logic: verdict, alerts, base58, formatting (unit-tested)
  AlertReceiver.java   background AlarmManager price checks + notifications
  SparkView.java       Canvas sparkline from CoinGecko 7d data
app/src/main/AndroidManifest.xml   solana: deep links, share target, permissions
build-apk.sh           one-command signed APK build (no Gradle)
tools/live_check.py    desktop mirror of the app's data calls
tests/CoreTest.java    17 desktop unit tests
docs/                  screenshots (live data, 11 Dec 2026)
examples/              raw live-check output
```

## Roadmap to dApp Store

- Mobile Wallet Adapter sign-in to auto-fill the Wallet tab from Seed Vault
- Home-screen widget (SOL price + top alert) and Seeker Genesis Token holder perks
- Push alerts via a relay for sub-minute latency (current: ~15 min on-device)
- Publish to the Solana dApp Store (APK + listing assets are ready)

Data attribution: CoinGecko API and Solana mainnet RPC. Not financial advice.
