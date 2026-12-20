#!/usr/bin/env python3
"""
LayarID Backend Auto-Scanner
----------------------------
- Membaca semua URL playlist M3U publik di scripts/sources.txt
- Memfilter HANYA 16 saluran TV lokal populer Indonesia
- Memindai setiap link (cek status HTTP + header #EXTM3U + latency)
- Menyimpan daftar link yang AKTIF (diurutkan dari tercepat) ke channels-active.json
"""

from __future__ import annotations

import json
import os
import re
import time
import urllib.parse
import urllib.request
from concurrent.futures import ThreadPoolExecutor, as_completed
from datetime import datetime, timezone
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SOURCES_FILE = ROOT / "scripts" / "sources.txt"
OUTPUT_FILE = ROOT / "channels-active.json"

USER_AGENT = "Mozilla/5.0 (Linux; Android 13; Mobile) LayarID-Scanner/1.0"
TIMEOUT_SEC = 8
MAX_WORKERS = 16

# 16 Saluran TV Lokal Populer Indonesia
POPULAR_CHANNELS = [
    {"id": "id-rcti", "name": "RCTI", "group": "Hiburan", "color": "#1D4E89", "keys": ["rcti"], "exclude": ["news", "world"]},
    {"id": "id-sctv", "name": "SCTV", "group": "Hiburan", "color": "#1F5F8B", "keys": ["sctv"]},
    {"id": "id-indosiar", "name": "Indosiar", "group": "Hiburan", "color": "#204A7A", "keys": ["indosiar"]},
    {"id": "id-mnctv", "name": "MNCTV", "group": "Hiburan", "color": "#6B2428", "keys": ["mnctv", "mnctv"]},
    {"id": "id-gtv", "name": "GTV", "group": "Hiburan", "color": "#2D3A6E", "keys": ["gtv", "globaltv"]},
    {"id": "id-transtv", "name": "Trans TV", "group": "Hiburan", "color": "#1B3B5C", "keys": ["transtv"]},
    {"id": "id-trans7", "name": "Trans7", "group": "Hiburan", "color": "#2B4C7E", "keys": ["trans7"]},
    {"id": "id-antv", "name": "antv", "group": "Hiburan", "color": "#7A1F23", "keys": ["antv"], "exclude": ["bantv", "kantv", "pantv", "mantv", "giantv"]},
    {"id": "id-tvone", "name": "tvOne", "group": "Berita", "color": "#6F1D24", "keys": ["tvone"]},
    {"id": "id-metrotv", "name": "Metro TV", "group": "Berita", "color": "#1B435D", "keys": ["metrotv"]},
    {"id": "id-kompastv", "name": "Kompas TV", "group": "Berita", "color": "#23324D", "keys": ["kompastv"]},
    {"id": "id-inews", "name": "iNews", "group": "Berita", "color": "#243C5A", "keys": ["inews"]},
    {"id": "id-cnn", "name": "CNN Indonesia", "group": "Berita", "color": "#7A1F23", "keys": ["cnnindonesia"]},
    {"id": "id-cnbc", "name": "CNBC Indonesia", "group": "Berita", "color": "#1B3B5C", "keys": ["cnbcindonesia"]},
    {"id": "id-moji", "name": "Moji", "group": "Olahraga", "color": "#2F4858", "keys": ["moji", "ochannel"]},
    {"id": "id-mentari", "name": "Mentari TV", "group": "Anak", "color": "#4A3B22", "keys": ["mentaritv"]},
]

# Server cadangan bawaan untuk saluran yang sering aktif
STATIC_SEEDS = {
    "id-tvone": [
        "https://op-group1-swiftservehd-1.dens.tv/h/h40/01.m3u8",
        "https://op-group1-swiftservehd-1.dens.tv/h/h40/02.m3u8",
        "https://op-group1-swiftservehd-1.dens.tv/s/s102/01.m3u8",
    ],
    "id-inews": [
        "https://op-group1-swiftservehd-1.dens.tv/h/h16/01.m3u8",
        "https://op-group1-swiftservehd-1.dens.tv/h/h16/02.m3u8",
    ],
    "id-cnn": [
        "https://live.cnnindonesia.com/livecnn/smil:cnntv.smil/playlist.m3u8",
    ],
    "id-cnbc": [
        "https://live.cnbcindonesia.com/livecnbc/smil:cnbctv.smil/playlist.m3u8",
    ],
    "id-kompastv": [
        "https://live.kompas.tv/hls/kompastv.m3u8",
    ],
    "id-metrotv": [
        "https://edge.metrotvnews.com:1935/live-edge/smil:metro.smil/playlist.m3u8",
    ],
}


def normalize(text: str) -> str:
    t = text.lower()
    t = re.sub(r"\([^)]*\)", "", t)
    t = re.sub(r"\[[^\]]*\]", "", t)
    t = re.sub(r"\b(hd|sd|fhd|uhd|4k|live|id)\b", "", t)
    t = re.sub(r"[^a-z0-9]", "", t)
    return t


def match_popular(raw_name: str) -> dict | None:
    norm = normalize(raw_name)
    if not norm:
        return None
    for ch in POPULAR_CHANNELS:
        for exc in ch.get("exclude", []):
            if exc in norm:
                break
        else:
            for k in ch["keys"]:
                if norm == k or (len(k) >= 4 and k in norm):
                    return ch
    return None


def load_source_urls() -> list[str]:
    if not SOURCES_FILE.exists():
        return []
    urls = []
    for line in SOURCES_FILE.read_text(encoding="utf-8").splitlines():
        s = line.strip()
        if s and not s.startswith("#") and (s.startswith("http://") or s.startswith("https://")):
            urls.append(s)
    return urls


def fetch_text(url: str) -> str:
    req = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
    with urllib.request.urlopen(req, timeout=15) as resp:
        return resp.read().decode("utf-8", errors="ignore")


def parse_m3u(text: str) -> list[dict]:
    entries = []
    cur_name = ""
    cur_logo = ""
    cur_ua = None
    cur_ref = None
    for raw in text.splitlines():
        line = raw.strip()
        if not line:
            continue
        if line.startswith("#EXTINF:"):
            logo_m = re.search(r'tvg-logo="([^"]*)"', line, re.I)
            cur_logo = logo_m.group(1) if logo_m else ""
            comma = line.rfind(",")
            cur_name = line[comma + 1 :].strip() if comma >= 0 else ""
            continue
        if line.lower().startswith("#extvlcopt:http-user-agent="):
            cur_ua = line.split("=", 1)[1].strip() or None
            continue
        if line.lower().startswith("#extvlcopt:http-referrer="):
            cur_ref = line.split("=", 1)[1].strip() or None
            continue
        if line.startswith("#"):
            continue
        if line.startswith("http://") or line.startswith("https://"):
            entries.append(
                {
                    "name": cur_name,
                    "logo": cur_logo,
                    "url": line,
                    "userAgent": cur_ua,
                    "referer": cur_ref,
                }
            )
            cur_name, cur_logo, cur_ua, cur_ref = "", "", None, None
    return entries


def check_stream(candidate: dict) -> dict | None:
    url = candidate["url"]
    headers = {"User-Agent": candidate.get("userAgent") or USER_AGENT}
    if candidate.get("referer"):
        headers["Referer"] = candidate["referer"]
    req = urllib.request.Request(url, headers=headers)
    t0 = time.monotonic()
    try:
        with urllib.request.urlopen(req, timeout=TIMEOUT_SEC) as resp:
            status = getattr(resp, "status", 200)
            if status >= 400:
                return None
            chunk = resp.read(2048)
            latency_ms = int((time.monotonic() - t0) * 1000)
            is_m3u8 = url.lower().split("?")[0].endswith(".m3u8")
            if is_m3u8 and b"#EXTM3U" not in chunk:
                return None
            return {
                "url": url,
                "label": f"{urllib.parse.urlparse(url).hostname or 'Server'} ({latency_ms}ms)",
                "latencyMs": latency_ms,
                "userAgent": candidate.get("userAgent"),
                "referer": candidate.get("referer"),
            }
    except Exception:
        return None


def main() -> None:
    source_urls = load_source_urls()
    print(f"[Scanner] Membaca {len(source_urls)} sumber playlist...")

    buckets: dict[str, dict] = {
        ch["id"]: {
            "id": ch["id"],
            "name": ch["name"],
            "group": ch["group"],
            "color": ch["color"],
            "logo": "",
            "candidates": {},
        }
        for ch in POPULAR_CHANNELS
    }

    for cid, urls in STATIC_SEEDS.items():
        for u in urls:
            buckets[cid]["candidates"][u] = {"url": u, "userAgent": None, "referer": None}

    for src_url in source_urls:
        try:
            text = fetch_text(src_url)
            entries = parse_m3u(text)
            print(f"  - {src_url}: {len(entries)} entri")
            for e in entries:
                matched = match_popular(e["name"])
                if not matched:
                    continue
                b = buckets[matched["id"]]
                if not b["logo"] and e["logo"].startswith("http"):
                    b["logo"] = e["logo"]
                b["candidates"][e["url"]] = e
        except Exception as exc:
            print(f"  ! Gagal mengambil {src_url}: {exc}")

    # Pindai semua kandidat secara paralel
    output_channels = []
    for ch in POPULAR_CHANNELS:
        b = buckets[ch["id"]]
        cands = list(b["candidates"].values())
        print(f"[Check] {ch['name']}: memindai {len(cands)} server...")
        active_sources = []
        if cands:
            with ThreadPoolExecutor(max_workers=MAX_WORKERS) as pool:
                futures = [pool.submit(check_stream, c) for c in cands]
                for fut in as_completed(futures):
                    res = fut.result()
                    if res:
                        active_sources.append(res)
        active_sources.sort(key=lambda s: s["latencyMs"])
        output_channels.append(
            {
                "id": b["id"],
                "name": b["name"],
                "group": b["group"],
                "color": b["color"],
                "logo": b["logo"],
                "sources": active_sources,
            }
        )
        print(f"   -> {len(active_sources)} server AKTIF")

    payload = {
        "updatedAt": datetime.now(timezone.utc).isoformat(),
        "totalChannels": len(output_channels),
        "channels": output_channels,
    }
    OUTPUT_FILE.write_text(json.dumps(payload, indent=2, ensure_ascii=False), encoding="utf-8")
    print(f"[Done] Disimpan ke {OUTPUT_FILE}")


if __name__ == "__main__":
    main()
