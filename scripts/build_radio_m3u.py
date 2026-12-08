#!/usr/bin/env python3
"""Build one verified Mexican radio M3U from Radio Browser and curated M3U sources."""
from __future__ import annotations

import re
import sys
import unicodedata
from collections import defaultdict
from datetime import datetime, timezone
from urllib.parse import urlsplit, urlunsplit

import requests

TIMEOUT = 18
SESSION = requests.Session()
SESSION.headers.update({"User-Agent": "MexicoTV-RadioCatalog/1.0 (+https://github.com/marceya/tvmexico)"})

RADIO_BROWSER = (
    "https://de1.api.radio-browser.info/json/stations/bycountrycodeexact/MX"
    "?hidebroken=true&order=votes&reverse=true&limit=10000"
)
M3U_SOURCES = [
    "https://raw.githubusercontent.com/AlonDrilich/radio-playlists/main/countries/mx.m3u",
    "https://raw.githubusercontent.com/AlonDrilich/radio-playlists/main/genres/regional-mexican.m3u",
    "https://raw.githubusercontent.com/AlonDrilich/radio-playlists/main/genres/cumbia.m3u",
    "https://www.ondachannels.com/lists/radio.m3u",
    "https://www.ondachannels.com/lists/radio.m3u8",
]

GENRES = [
    ("Regional Mexicano", ["regional mexicano", "banda", "norteno", "norteño", "grupera", "ranchera", "corridos", "sierreño", "sierreno", "duranguense", "tierra caliente"]),
    ("Cumbia", ["cumbia", "sonidera", "sonidero", "tropical"]),
    ("Pop", ["pop", "hits", "exitos", "éxitos", "top 40"]),
    ("Rock", ["rock", "metal", "alternativo", "alternative", "indie"]),
    ("Banda", ["banda sinaloense", "banda"]),
    ("Norteña", ["nortena", "norteña", "norteno", "norteño"]),
    ("Salsa y Merengue", ["salsa", "merengue", "bachata"]),
    ("Balada y Romántica", ["balada", "romantica", "romántica", "romance"]),
    ("Electrónica", ["electronica", "electrónica", "dance", "techno", "house", "trance"]),
    ("Jazz y Blues", ["jazz", "blues"]),
    ("Clásica", ["clasica", "clásica", "classical", "opera", "ópera"]),
    ("Cristiana", ["cristiana", "cristiano", "gospel", "religiosa"]),
    ("Noticias y Debate", ["noticias", "news", "noticiero", "informacion", "información", "debate"]),
    ("Deportes", ["deportes", "sports"]),
    ("Cultura y Educación", ["cultura", "educacion", "educación", "universitaria", "educativa"]),
    ("Música Variada", ["musica", "música", "variedad", "various"]),
]

def norm(value: str) -> str:
    value = unicodedata.normalize("NFKD", str(value or "").casefold())
    value = "".join(c for c in value if not unicodedata.combining(c))
    return re.sub(r"[^a-z0-9]+", " ", value).strip()

def clean_url(url: str) -> str:
    url = (url or "").strip()
    if not url.startswith(("http://", "https://")):
        return ""
    p = urlsplit(url)
    return urlunsplit((p.scheme.lower(), p.netloc.lower(), p.path, p.query, ""))

def parse_extinf(line: str):
    attrs = {}
    for key, value in re.findall(r'([\w-]+)="([^"]*)"', line):
        attrs[key.lower()] = value
    name = line.rsplit(",", 1)[-1].strip() if "," in line else attrs.get("tvg-name", "")
    return attrs, name

def parse_m3u(content: str):
    rows, pending = [], None
    for raw in content.replace("\ufeff", "").splitlines():
        line = raw.strip()
        if not line:
            continue
        if line.upper().startswith("#EXTINF"):
            pending = parse_extinf(line)
        elif not line.startswith("#") and pending:
            attrs, name = pending
            rows.append({
                "name": name or attrs.get("tvg-name") or "Estación sin nombre",
                "url": clean_url(line),
                "tags": attrs.get("group-title", ""),
                "city": attrs.get("tvg-city", ""),
                "state": attrs.get("tvg-state", ""),
                "country": "Mexico",
                "source": "M3U externa",
                "votes": 0,
            })
            pending = None
    return rows

def fetch_json():
    response = SESSION.get(RADIO_BROWSER, timeout=TIMEOUT)
    response.raise_for_status()
    data = response.json()
    result = []
    for station in data:
        if station.get("lastcheckok") != 1:
            continue
        url = clean_url(station.get("url_resolved") or station.get("url"))
        if not url:
            continue
        result.append({
            "name": station.get("name") or "Estación sin nombre",
            "url": url,
            "tags": station.get("tags") or "",
            "city": station.get("city") or "",
            "state": station.get("state") or "",
            "country": station.get("country") or "Mexico",
            "source": "Radio Browser",
            "votes": int(station.get("votes") or 0),
            "lastcheckok": 1,
        })
    return result

def genre_for(station):
    text = norm(" ".join([station.get("tags", ""), station.get("name", "")]))
    for genre, words in GENRES:
        if any(norm(word) in text for word in words):
            return genre
    return "Música Variada"

def city_for(station):
    city = (station.get("city") or "").strip()
    state = (station.get("state") or "").strip()
    if city and state and norm(city) != norm(state):
        return f"{city}, {state}"
    return city or state or "Ubicación no especificada"

def is_dead(url: str) -> bool:
    """Remove definite dead links; retain 403/405/429 because many streams block probes."""
    try:
        response = SESSION.get(url, headers={"Range": "bytes=0-0"}, stream=True,
                               timeout=(6, 9), allow_redirects=True)
        code = response.status_code
        response.close()
        return code in (404, 410) or code >= 500
    except requests.RequestException:
        return True

def main():
    stations = []
    try:
        stations.extend(fetch_json())
        print(f"Radio Browser verificado: {len(stations)}", flush=True)
    except Exception as exc:
        print(f"AVISO: Radio Browser no disponible: {exc}", file=sys.stderr)

    for source in M3U_SOURCES:
        try:
            response = SESSION.get(source, timeout=TIMEOUT)
            response.raise_for_status()
            found = parse_m3u(response.text)
            stations.extend(found)
            print(f"Fuente {source}: {len(found)} estaciones", flush=True)
        except Exception as exc:
            print(f"AVISO: fuente omitida {source}: {exc}", file=sys.stderr)

    # Deduplicate first by canonical stream URL, then by normalized station name + location.
    by_url, by_identity = {}, {}
    for station in stations:
        url = clean_url(station.get("url", ""))
        name = (station.get("name") or "").strip()
        if not url or not name:
            continue
        station["url"] = url
        key = norm(name) + "|" + norm(city_for(station))
        old = by_url.get(url) or by_identity.get(key)
        if old:
            # Prefer Radio Browser metadata (verified flag, city, tags) and higher vote count.
            score = (station.get("source") == "Radio Browser", bool(station.get("city") or station.get("state")), station.get("votes", 0))
            old_score = (old.get("source") == "Radio Browser", bool(old.get("city") or old.get("state")), old.get("votes", 0))
            if score > old_score:
                by_url.pop(old.get("url", ""), None)
                by_identity.pop(norm(old.get("name", "")) + "|" + norm(city_for(old)), None)
                by_url[url] = station
                by_identity[key] = station
        else:
            by_url[url] = station
            by_identity[key] = station

    unique = list(by_url.values())
    # Radio Browser's lastcheckok=1 is authoritative. Probe only non-RB seed links.
    checked, dead = [], 0
    for station in unique:
        if station.get("source") != "Radio Browser" and is_dead(station["url"]):
            dead += 1
            continue
        checked.append(station)

    checked.sort(key=lambda s: (norm(genre_for(s)), norm(city_for(s)), norm(s.get("name", ""))))
    lines = [
        "#EXTM3U",
        f"# Generated: {datetime.now(timezone.utc).isoformat()}",
        "# Sources: Radio Browser verified Mexico + curated Mexican radio M3U lists",
        "# radio=true marks audio stations for compatible IPTV players",
    ]
    for station in checked:
        genre = genre_for(station)
        city = city_for(station)
        name = re.sub(r"[\r\n,]+", " ", station["name"]).strip()
        group = f"{genre} | {city}"
        lines.append(f'#EXTINF:-1 radio="true" tvg-name="{name}" group-title="{group}",{name}')
        lines.append(station["url"])

    if not checked:
        raise RuntimeError("No se obtuvo ninguna estación; se cancela para no reemplazar la lista por un archivo vacío.")

    output = "\n".join(lines) + "\n"
    with open("radio-mexico.m3u", "w", encoding="utf-8", newline="\n") as f:
        f.write(output)

    print(f"TOTAL final: {len(checked)} | duplicados depurados: {len(stations)-len(unique)} | enlaces caídos externos: {dead}")
    print(f"Archivo: radio-mexico.m3u ({len(output.encode('utf-8'))} bytes)")

if __name__ == "__main__":
    main()
