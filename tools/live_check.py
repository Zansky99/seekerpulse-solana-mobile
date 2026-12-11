#!/usr/bin/env python3
"""Desktop mirror of SeekerPulse's data calls, for judges without a phone.

Runs the exact CoinGecko endpoints the Android app uses (Pulse watchlist,
Trending pools, Token Check, Wallet balances) plus Solana RPC, and prints
what the app would show. Key from COINGECKO_API_KEY env only.
"""
import json, os, sys, urllib.request

BASE = "https://pro-api.coingecko.com/api/v3"
RPC = os.environ.get("SOLANA_RPC_URL", "https://api.mainnet-beta.solana.com")
BONK = "DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263"

def get(path, key):
    req = urllib.request.Request(BASE + path, headers={
        "x-cg-pro-api-key": key, "User-Agent": "SeekerPulse/1.0 live-check"})
    with urllib.request.urlopen(req, timeout=30) as r:
        return json.load(r)

def rpc(method, params):
    body = json.dumps({"jsonrpc": "2.0", "id": 1, "method": method, "params": params}).encode()
    req = urllib.request.Request(RPC, data=body, headers={"Content-Type": "application/json"})
    with urllib.request.urlopen(req, timeout=30) as r:
        return json.load(r)

def main():
    key = os.environ.get("COINGECKO_API_KEY", "").strip()
    if not key:
        print("Set COINGECKO_API_KEY first (see .env.example)"); return 2
    mint = sys.argv[1] if len(sys.argv) > 1 else BONK
    wallet = sys.argv[2] if len(sys.argv) > 2 else None
    out = {}
    markets = get("/coins/markets?vs_currency=usd&ids=solana,jupiter-exchange-solana,bonk,"
                  "dogwifcoin,pyth-network,raydium&sparkline=true&price_change_percentage=24h,7d", key)
    out["pulse"] = [{"symbol": c["symbol"].upper(), "price_usd": c["current_price"],
                     "change_24h_pct": c.get("price_change_percentage_24h"),
                     "sparkline_points": len(c["sparkline_in_7d"]["price"])} for c in markets]
    pools = get("/onchain/networks/solana/trending_pools?page=1", key)["data"][:5]
    out["trending_pools"] = [{"name": p["attributes"]["name"],
        "liquidity_usd": p["attributes"].get("reserve_in_usd"),
        "volume_24h_usd": (p["attributes"].get("volume_usd") or {}).get("h24"),
        "change_24h_pct": (p["attributes"].get("price_change_percentage") or {}).get("h24")}
        for p in pools]
    info = get(f"/onchain/networks/solana/tokens/{mint}/info", key)["data"]["attributes"]
    tok = get(f"/onchain/networks/solana/tokens/{mint}?include=top_pools", key)
    ta = tok["data"]["attributes"]
    liq = tok["included"][0]["attributes"]["reserve_in_usd"] if tok.get("included") else None
    out["token_check"] = {"mint": mint, "name": info.get("name"), "symbol": info.get("symbol"),
        "price_usd": ta.get("price_usd"), "gt_score": info.get("gt_score"),
        "holders": (info.get("holders") or {}).get("count"),
        "top10_pct": ((info.get("holders") or {}).get("distribution_percentage") or {}).get("top_10"),
        "mint_authority": info.get("mint_authority"), "freeze_authority": info.get("freeze_authority"),
        "top_pool_liquidity_usd": liq}
    out["solana_rpc"] = {"slot": rpc("getSlot", [])["result"],
                         "health": rpc("getHealth", [])["result"]}
    if wallet:
        bal = get(f"/onchain/wallets/{wallet}/balances?networks=solana", key)["data"]["attributes"]
        out["wallet"] = {"address": wallet, "total_value_usd": bal.get("total_value_usd"),
            "total_holdings": bal.get("total_holdings"),
            "top": [{"symbol": b.get("symbol"), "value_usd": b.get("value_usd")}
                    for b in (bal.get("balances") or [])[:5]],
            "sol_balance_rpc": rpc("getBalance", [wallet])["result"]["value"] / 1e9}
    print(json.dumps(out, indent=2))
    return 0

if __name__ == "__main__":
    raise SystemExit(main())
