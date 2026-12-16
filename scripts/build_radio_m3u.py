#!/usr/bin/env python3
"""Build the Mexico + international Regional/Cumbia radio catalog; transient probes never erase streams."""
from __future__ import annotations
import re, sys, unicodedata
from datetime import datetime, timezone
from urllib.parse import urlsplit, urlunsplit
import requests

BASE = "https://de1.api.radio-browser.info"
TIMEOUT = 18
S = requests.Session()
S.headers.update({"User-Agent": "MexicoTV-RadioCatalog/1.1 (+https://github.com/marceya/tvmexico)"})
SOURCES = [
    ("Mexico", "https://raw.githubusercontent.com/AlonDrilich/radio-playlists/main/countries/mx.m3u"),
    ("Regional Mexicano internacional", "https://raw.githubusercontent.com/AlonDrilich/radio-playlists/main/genres/regional-mexican.m3u"),
    ("Cumbia internacional", "https://raw.githubusercontent.com/AlonDrilich/radio-playlists/main/genres/cumbia.m3u"),
]
TAGS = ["cumbia", "regional mexicano", "regional-mexican", "grupera", "norteno", "norteño", "banda"]

GENRES = [
 ("Cumbia", ["cumbia", "sonidera", "sonidero"]),
 ("Regional Mexicano", ["regional mexicano", "regional-mexican", "grupera", "banda", "norteno", "norteño", "ranchera", "corridos", "sierreño", "sierreno", "duranguense", "tierra caliente"]),
 ("Salsa y Merengue", ["salsa", "merengue", "bachata"]),
 ("Pop", ["pop", "hits", "exitos", "éxitos", "top 40"]),
 ("Rock", ["rock", "metal", "alternativo", "alternative", "indie"]),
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

def norm(v):
    v = unicodedata.normalize("NFKD", str(v or "").casefold())
    return re.sub(r"[^a-z0-9]+", " ", "".join(c for c in v if not unicodedata.combining(c))).strip()

def clean_url(url):
    url = (url or "").strip()
    if not url.startswith(("http://", "https://")): return ""
    p = urlsplit(url)
    return urlunsplit((p.scheme.lower(), p.netloc.lower(), p.path, p.query, ""))

def extinf(line):
    attrs = {k.lower(): v for k, v in re.findall(r'([\w-]+)="([^"]*)"', line)}
    return attrs, (line.rsplit(",", 1)[-1].strip() if "," in line else attrs.get("tvg-name", ""))

def parse_m3u(content, source_label):
    rows, pending = [], None
    for raw in content.replace("\ufeff", "").splitlines():
        line = raw.strip()
        if line.upper().startswith("#EXTINF"):
            pending = extinf(line)
        elif line and not line.startswith("#") and pending:
            a, name = pending
            rows.append({
                "name": name or a.get("tvg-name") or "Estación sin nombre",
                "url": clean_url(line), "tags": a.get("group-title", ""),
                "city": a.get("tvg-city", ""), "state": a.get("tvg-state", ""),
                "country": ("México" if source_label == "Mexico" else (a.get("tvg-country") or a.get("country") or "")),
                "countrycode": a.get("tvg-countrycode", ""),
                "source": source_label, "votes": 0, "verified": False,
            })
            pending = None
    return rows

def from_rb(station, source):
    if station.get("lastcheckok") != 1: return None
    url = clean_url(station.get("url_resolved") or station.get("url"))
    if not url: return None
    return {
        "name": station.get("name") or "Estación sin nombre", "url": url,
        "tags": station.get("tags") or "", "city": station.get("city") or "",
        "state": station.get("state") or "", "country": station.get("country") or "",
        "countrycode": station.get("countrycode") or "",
        "source": source, "votes": int(station.get("votes") or 0), "verified": True,
    }

def fetch_rb(path, label):
    r = S.get(BASE + path, timeout=TIMEOUT)
    r.raise_for_status()
    return [x for item in r.json() if (x := from_rb(item, label))]

def genre(s):
    t = norm(s.get("tags", "") + " " + s.get("name", ""))
    for g, words in GENRES:
        if any(norm(w) in t for w in words): return g
    return "Música Variada"

def country(s):
    if s.get("country"): return s["country"].strip()
    code = (s.get("countrycode") or "").upper()
    return {"MX":"México","US":"Estados Unidos","GT":"Guatemala","SV":"El Salvador",
            "HN":"Honduras","NI":"Nicaragua","CR":"Costa Rica","PA":"Panamá",
            "CO":"Colombia","VE":"Venezuela","EC":"Ecuador","PE":"Perú",
            "BO":"Bolivia","PY":"Paraguay","AR":"Argentina","CL":"Chile",
            "UY":"Uruguay","DO":"República Dominicana","PR":"Puerto Rico",
            "CU":"Cuba","ES":"España"}.get(code, code or "País no especificado")

def location(s):
    bits = [x.strip() for x in (s.get("city"), s.get("state")) if x and x.strip()]
    # Radio Browser often supplies state but not city; retain it as regional location.
    return ", ".join(dict.fromkeys(bits)) or "Ubicación no especificada"

def dead(url):
    try:
        r = S.get(url, headers={"Range":"bytes=0-0"}, stream=True, timeout=(5,8), allow_redirects=True)
        code = r.status_code
        r.close()
        return code in (404,410) or code >= 500
    except requests.RequestException:
        # A timeout or temporary network failure is not proof that a station is dead.
        return False

def main():
    stations = []
    try:
        mx = fetch_rb("/json/stations/bycountrycodeexact/MX?hidebroken=true&order=votes&reverse=true&limit=10000", "Radio Browser México")
        stations.extend(mx)
        print(f"Radio Browser México verificado: {len(mx)}", flush=True)
    except Exception as e:
        print(f"AVISO Radio Browser México: {e}", file=sys.stderr)

    for tag in TAGS:
        try:
            found = fetch_rb(f"/json/stations/bytag/{requests.utils.quote(tag)}?hidebroken=true&order=votes&reverse=true&limit=5000",
                             f"Radio Browser género: {tag}")
            # Global tag query contributes only Cumbia/Regional Mexicano, not unrelated categories.
            stations.extend(x for x in found if genre(x) in ("Cumbia", "Regional Mexicano"))
        except Exception as e:
            print(f"AVISO etiqueta {tag}: {e}", file=sys.stderr)

    for label, url in SOURCES:
        try:
            r = S.get(url, timeout=TIMEOUT); r.raise_for_status()
            found = parse_m3u(r.text, label)
            stations.extend(found)
            print(f"{label}: {len(found)} entradas", flush=True)
        except Exception as e:
            print(f"AVISO fuente {label}: {e}", file=sys.stderr)

    # Deduplicate by stream URL; keep the best metadata and verified Radio Browser record.
    unique = {}
    for s in stations:
        u, n = clean_url(s.get("url")), (s.get("name") or "").strip()
        if not u or not n: continue
        s["url"] = u
        old = unique.get(u)
        score = (bool(s.get("verified")), bool(s.get("city") or s.get("state")),
                 bool(s.get("country") or s.get("countrycode")), int(s.get("votes") or 0))
        oldscore = ((bool(old.get("verified")), bool(old.get("city") or old.get("state")),
                    bool(old.get("country") or old.get("countrycode")), int(old.get("votes") or 0)) if old else None)
        if old is None or score > oldscore: unique[u] = s

    # Drop duplicate station names in the same country/location even if mirrored URLs differ.
    by_identity = {}
    for s in unique.values():
        key = "|".join((norm(s["name"]), norm(country(s)), norm(location(s))))
        old = by_identity.get(key)
        if old is None or (bool(s.get("verified")), int(s.get("votes") or 0)) > (bool(old.get("verified")), int(old.get("votes") or 0)):
            by_identity[key] = s

    # Radio Browser verified records are already health-checked; probe curated M3U links.
    final, dead_count = [], 0
    for s in by_identity.values():
        if not s.get("verified") and dead(s["url"]):
            dead_count += 1
            continue
        final.append(s)

    final.sort(key=lambda s: (norm(genre(s)), norm(country(s)), norm(location(s)), norm(s["name"])))
    lines = [
        "#EXTM3U",
        f"# Generado: {datetime.now(timezone.utc).isoformat()}",
        "# Alcance: México completo + emisoras internacionales de Regional Mexicano y Cumbia",
        "# Radio Browser: solo lastcheckok=1; fuentes M3U externas: comprobación HTTP semanal",
        "# radio=true identifica audio para reproductores IPTV compatibles",
    ]
    for s in final:
        g, c, loc = genre(s), country(s), location(s)
        name = re.sub(r'[\r\n,"]+', " ", s["name"]).strip()
        group = f"{g} | {c} | {loc}"
        lines.append(f'#EXTINF:-1 radio="true" tvg-name="{name}" tvg-country="{c}" tvg-city="{loc}" group-title="{group}",{name}')
        lines.append(s["url"])

    if not final:
        raise RuntimeError("No hay estaciones; se cancela para no reemplazar el catálogo por un archivo vacío.")
    output = "\n".join(lines) + "\n"
    with open("radio-mexico.m3u", "w", encoding="utf-8", newline="\n") as f: f.write(output)
    print(f"TOTAL: {len(final)} | duplicados: {len(stations)-len(unique)+len(unique)-len(by_identity)} | enlaces externos caídos: {dead_count}")
    print(f"México + internacionales Regional/Cumbia; archivo {len(output.encode('utf-8'))} bytes")

if __name__ == "__main__": main()
