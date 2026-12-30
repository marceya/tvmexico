#!/usr/bin/env python3
"""Build a Mexico-only radio catalog, grouped by genre and Mexican state.

Only streams that pass a bounded HTTP/audio probe are emitted. A failed probe is
retried; inconclusive or dead links are excluded from the generated playlist.
"""
from __future__ import annotations

import concurrent.futures
import re
import sys
import unicodedata
from datetime import datetime, timezone
from urllib.parse import urljoin, urlsplit, urlunsplit

import requests

BASE = "https://de1.api.radio-browser.info"
TIMEOUT = (5, 8)
MAX_STATIONS = 10000
MAX_WORKERS = 24
S = requests.Session()
S.headers.update({
    "User-Agent": "MexicoTV-RadioCatalog/2.0 (+https://github.com/marceya/tvmexico)",
    "Icy-MetaData": "0",
})

STATES = {
    "aguascalientes": "Aguascalientes",
    "baja california": "Baja California",
    "baja california norte": "Baja California",
    "baja california sur": "Baja California Sur",
    "campeche": "Campeche",
    "chiapas": "Chiapas",
    "chihuahua": "Chihuahua",
    "ciudad de mexico": "Ciudad de México",
    "cdmx": "Ciudad de México",
    "distrito federal": "Ciudad de México",
    "coahuila": "Coahuila",
    "coahuila de zaragoza": "Coahuila",
    "colima": "Colima",
    "durango": "Durango",
    "guanajuato": "Guanajuato",
    "guerrero": "Guerrero",
    "hidalgo": "Hidalgo",
    "jalisco": "Jalisco",
    "mexico": "Estado de México",
    "estado de mexico": "Estado de México",
    "michoacan": "Michoacán",
    "michoacan de ocampo": "Michoacán",
    "morelos": "Morelos",
    "nayarit": "Nayarit",
    "nuevo leon": "Nuevo León",
    "oaxaca": "Oaxaca",
    "puebla": "Puebla",
    "queretaro": "Querétaro",
    "queretaro de arteaga": "Querétaro",
    "quintana roo": "Quintana Roo",
    "san luis potosi": "San Luis Potosí",
    "sinaloa": "Sinaloa",
    "sonora": "Sonora",
    "tabasco": "Tabasco",
    "tamaulipas": "Tamaulipas",
    "tlaxcala": "Tlaxcala",
    "veracruz": "Veracruz",
    "veracruz de ignacio de la llave": "Veracruz",
    "yucatan": "Yucatán",
    "zacatecas": "Zacatecas",
}
STATE_ABBR = {
    "ags": "Aguascalientes", "bc": "Baja California", "bcs": "Baja California Sur",
    "camp": "Campeche", "chis": "Chiapas", "chih": "Chihuahua", "cdmx": "Ciudad de México",
    "df": "Ciudad de México", "coah": "Coahuila", "col": "Colima", "dgo": "Durango",
    "gto": "Guanajuato", "gro": "Guerrero", "hgo": "Hidalgo", "jal": "Jalisco",
    "edomex": "Estado de México", "mex": "Estado de México", "mich": "Michoacán",
    "mor": "Morelos", "nay": "Nayarit", "nl": "Nuevo León", "oax": "Oaxaca",
    "pue": "Puebla", "qro": "Querétaro", "qroo": "Quintana Roo", "slp": "San Luis Potosí",
    "sin": "Sinaloa", "son": "Sonora", "tab": "Tabasco", "tamps": "Tamaulipas",
    "tlax": "Tlaxcala", "ver": "Veracruz", "yuc": "Yucatán", "zac": "Zacatecas",
}
GENRES = [
    ("Cumbia", ["cumbia", "sonidera", "sonidero"]),
    ("Regional Mexicano", ["regional mexicano", "regional-mexican", "grupera", "banda", "norteno", "norteño", "ranchera", "corridos", "sierreño", "sierreno", "duranguense", "tierra caliente", "huapango"]),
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

def norm(value):
    value = unicodedata.normalize("NFKD", str(value or "").casefold())
    return re.sub(r"[^a-z0-9]+", " ", "".join(c for c in value if not unicodedata.combining(c))).strip()

def clean_url(value):
    value = (value or "").strip()
    if not value.startswith(("http://", "https://")):
        return ""
    p = urlsplit(value)
    return urlunsplit((p.scheme.lower(), p.netloc.lower(), p.path, p.query, ""))

def canonical_state(raw, city=""):
    value = str(raw or "").strip()
    if not value and city:
        # Some station records append the state after a comma in the city field.
        value = city.rsplit(",", 1)[-1].strip() if "," in city else ""
    key = norm(value)
    key = re.sub(r"\s+mexico$", "", key).strip()
    return STATES.get(key) or STATE_ABBR.get(key) or (value if value else "Estado no identificado")

def canonical_city(city, state):
    city = str(city or "").strip()
    if "," not in city:
        return city
    head, tail = city.rsplit(",", 1)
    if canonical_state(tail.strip()) == state:
        return head.strip()
    return city

def genre(station):
    text = norm((station.get("tags") or "") + " " + (station.get("name") or ""))
    for label, words in GENRES:
        if any(norm(word) in text for word in words):
            return label
    return "Música Variada"

def rb_station(item):
    if item.get("lastcheckok") != 1:
        return None
    if (item.get("countrycode") or "").upper() != "MX":
        return None
    url = clean_url(item.get("url_resolved") or item.get("url"))
    name = (item.get("name") or "").strip()
    if not url or not name:
        return None
    city = (item.get("city") or "").strip()
    state = canonical_state(item.get("state"), city)
    city = canonical_city(city, state)
    return {
        "name": name, "url": url, "tags": item.get("tags") or "",
        "city": city, "state": state, "country": "México",
        "source": "Radio Browser", "votes": int(item.get("votes") or 0),
        "genre": genre({"tags": item.get("tags") or "", "name": name}),
    }

def extinf(line):
    attrs = {k.lower(): v for k, v in re.findall(r'([\w-]+)="([^"]*)"', line)}
    return attrs, (line.rsplit(",", 1)[-1].strip() if "," in line else attrs.get("tvg-name", ""))

def parse_m3u(content, label):
    rows, pending = [], None
    for raw in content.replace("\ufeff", "").splitlines():
        line = raw.strip()
        if line.upper().startswith("#EXTINF"):
            pending = extinf(line)
        elif line and not line.startswith("#") and pending:
            attrs, name = pending
            code = (attrs.get("tvg-countrycode") or attrs.get("country-code") or "").upper()
            country = (attrs.get("tvg-country") or attrs.get("country") or "").strip().casefold()
            # External playlists are accepted only when their metadata explicitly says Mexico.
            if label == "Lista M3U México" or code == "MX" or country in ("mx", "mexico", "méxico"):
                city = attrs.get("tvg-city", "").strip()
                state = canonical_state(attrs.get("tvg-state", ""), city)
                city = canonical_city(city, state)
                rows.append({
                    "name": name or attrs.get("tvg-name") or "Estación sin nombre",
                    "url": clean_url(line), "tags": attrs.get("group-title", ""),
                    "city": city, "state": state, "country": "México",
                    "source": label, "votes": 0,
                    "genre": genre({"tags": attrs.get("group-title", ""), "name": name}),
                })
            pending = None
    return rows

def fetch_candidates():
    url = BASE + f"/json/stations/bycountrycodeexact/MX?hidebroken=true&order=votes&reverse=true&limit={MAX_STATIONS}"
    response = S.get(url, timeout=TIMEOUT)
    response.raise_for_status()
    rows = [x for item in response.json() if (x := rb_station(item))]
    print(f"Radio Browser: {len(rows)} candidatas mexicanas con lastcheckok=1", flush=True)

    # Supplement the directory with the maintained Mexico M3U; no global playlists
    # are merged, so foreign stations cannot leak into the national-state catalog.
    source_url = "https://raw.githubusercontent.com/AlonDrilich/radio-playlists/main/countries/mx.m3u"
    try:
        response = S.get(source_url, timeout=TIMEOUT)
        response.raise_for_status()
        extra = parse_m3u(response.text, "Lista M3U México")
        rows.extend(extra)
        print(f"Lista M3U México: {len(extra)} candidatas con metadatos mexicanos", flush=True)
    except requests.RequestException as exc:
        print(f"AVISO: no se pudo consultar M3U complementaria: {exc}", file=sys.stderr)
    return rows

PROBE_REASONS = {}
PROBE_LOCK = __import__("threading").Lock()

def probe_reason(reason):
    with PROBE_LOCK:
        PROBE_REASONS[reason] = PROBE_REASONS.get(reason, 0) + 1

def probe_once(url):
    """Return True only for a recognizable audio stream or a reachable HLS media target."""
    try:
        with requests.get(url, headers={"Range": "bytes=0-4095", "Icy-MetaData": "0"},
                          stream=True, timeout=TIMEOUT, allow_redirects=True) as response:
            if response.status_code < 200 or response.status_code >= 400:
                probe_reason("HTTP " + str(response.status_code))
                return False
            data = response.raw.read(4096, decode_content=True)
            if not data:
                probe_reason("respuesta vacía")
                return False
            ctype = (response.headers.get("Content-Type") or "").casefold()
            prefix = data[:1024].lstrip().casefold()
            if "text/html" in ctype or prefix.startswith((b"<!doctype html", b"<html", b"<head", b"{")):
                probe_reason("HTML/JSON")
                return False
            if data.lstrip().startswith(b"#EXTM3U"):
                text = data.decode("utf-8", "ignore")
                targets = [x.strip() for x in text.splitlines()
                           if x.strip() and not x.lstrip().startswith("#")]
                if not targets:
                    probe_reason("HLS sin segmentos")
                    return False
                child = urljoin(response.url, targets[0])
                with requests.get(child, headers={"Range": "bytes=0-1023"},
                                  stream=True, timeout=TIMEOUT, allow_redirects=True) as nested:
                    if nested.status_code < 200 or nested.status_code >= 400:
                        probe_reason("segmento HLS HTTP " + str(nested.status_code))
                        return False
                    body = nested.raw.read(1024, decode_content=True)
                    if not body:
                        probe_reason("segmento HLS vacío")
                        return False
                    nested_type = (nested.headers.get("Content-Type") or "").casefold()
                    nested_prefix = body[:512].lstrip().casefold()
                    ok = not ("text/html" in nested_type or nested_prefix.startswith((b"<!doctype html", b"<html", b"{")))
                    probe_reason("HLS activo" if ok else "segmento HLS HTML")
                    return ok
            if any(x in ctype for x in ("audio/", "application/ogg", "application/octet-stream")):
                probe_reason("audio MIME")
                return True
            if data.startswith((b"ID3", b"OggS", b"fLaC", b"RIFF", b"\\xff\\xfb", b"\\xff\\xf3", b"\\xff\\xf2")):
                probe_reason("firma de audio")
                return True
            if len(data) >= 512 and not any(x in prefix for x in (b"<html", b"access denied", b"not found", b"forbidden", b"error")):
                probe_reason("binario sin MIME")
                return True
            probe_reason("respuesta no reconocida")
            return False
    except requests.RequestException as exc:
        probe_reason(type(exc).__name__)
        return False

def probe(url):
    return probe_once(url) or probe_once(url)

def main():
    candidates = fetch_candidates()
    # Deduplicate by URL first, preferring richer metadata and the Radio Browser vote count.
    by_url = {}
    for station in candidates:
        station["url"] = clean_url(station.get("url"))
        if not station["url"] or not station.get("name"):
            continue
        old = by_url.get(station["url"])
        score = (bool(station.get("city")), station.get("state") != "Estado no identificado",
                 int(station.get("votes") or 0))
        old_score = ((bool(old.get("city")), old.get("state") != "Estado no identificado",
                      int(old.get("votes") or 0)) if old else None)
        if old is None or score > old_score:
            by_url[station["url"]] = station

    # Preserve distinct stations in different cities; collapse only same name + state + city.
    identities = {}
    for station in by_url.values():
        key = "|".join((norm(station["name"]), norm(station["state"]), norm(station["city"])))
        old = identities.get(key)
        if old is None or int(station.get("votes") or 0) > int(old.get("votes") or 0):
            identities[key] = station

    stations = list(identities.values())
    print(f"Comprobando audio/manifest de {len(stations)} señales…", flush=True)
    active = []
    with concurrent.futures.ThreadPoolExecutor(max_workers=MAX_WORKERS) as pool:
        futures = {pool.submit(probe, item["url"]): item for item in stations}
        done = 0
        for future in concurrent.futures.as_completed(futures):
            done += 1
            station = futures[future]
            try:
                ok = future.result()
            except Exception:
                ok = False
            if ok:
                active.append(station)
            if done % 100 == 0 or done == len(futures):
                print(f"Pruebas: {done}/{len(futures)} | señales confirmadas: {len(active)}", flush=True)

    if not active:
        print("Diagnóstico de pruebas: " + repr(PROBE_REASONS), file=sys.stderr)
        raise RuntimeError("Ninguna señal pasó la prueba de audio; no se reemplaza el catálogo existente.")
    print("Diagnóstico de pruebas: " + repr(PROBE_REASONS), flush=True)

    active.sort(key=lambda x: (norm(x["genre"]), norm(x["state"]), norm(x["city"]), norm(x["name"])))
    lines = [
        "#EXTM3U",
        f"# Generado: {datetime.now(timezone.utc).isoformat()}",
        "# México: emisoras con metadatos mexicanos; URLs comprobadas mediante respuesta multimedia.",
        "# Clasificación: género | estado; ciudad incluida en el nombre de cada estación.",
        '#EXTINF radio="true" tvg-type="radio" group-title="Información",Catálogo de radio México',
    ]
    # The app parser ignores the descriptive header if it is not paired with a URL, so
    # emit only normal station entries below (the header comment remains harmless).
    lines = lines[:4]
    for station in active:
        name = re.sub(r'[\r\n,"]+', " ", station["name"]).strip()
        city = re.sub(r'[\r\n,"]+', " ", station.get("city") or "").strip()
        state = station["state"]
        display = f"{name} — {city} · {state}" if city else f"{name} — {state}"
        group = f'{station["genre"]} | México | {state}'
        lines.append(
            f'#EXTINF:-1 radio="true" tvg-type="radio" tvg-name="{display}" '
            f'tvg-country="México" tvg-state="{state}" tvg-city="{state}" '
            f'group-title="{group}",{display}'
        )
        lines.append(station["url"])

    output = "\n".join(lines) + "\n"
    with open("radio-mexico.m3u", "w", encoding="utf-8", newline="\n") as handle:
        handle.write(output)
    states = len({x["state"] for x in active})
    genres = len({x["genre"] for x in active})
    print(f"RESULTADO: {len(active)} señales activas | {states}/32 estados identificados | {genres} géneros")
    print(f"Duplicados retirados: {len(candidates) - len(identities)}")
    print(f"Archivo radio-mexico.m3u: {len(output.encode('utf-8'))} bytes")

if __name__ == "__main__":
    main()
