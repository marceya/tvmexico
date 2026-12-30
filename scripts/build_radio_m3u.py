#!/usr/bin/env python3
"""Build a verified Mexican radio catalog, classified by genre, state and city."""
from __future__ import annotations

import csv
import re
import sys
import unicodedata
from concurrent.futures import ThreadPoolExecutor, as_completed
from datetime import datetime, timezone
from urllib.parse import urljoin, urlsplit, urlunsplit

import requests

BASE = "https://de1.api.radio-browser.info"
TIMEOUT = (4, 5)
MAX_WORKERS = 32
S = requests.Session()
S.headers.update({
    "User-Agent": "MexicoTV-RadioCatalog/2.0 (+https://github.com/marceya/tvmexico)",
    "Accept": "*/*",
})

SOURCES = [
    ("México", "https://raw.githubusercontent.com/AlonDrilich/radio-playlists/main/countries/mx.m3u"),
    ("Regional Mexicano internacional", "https://raw.githubusercontent.com/AlonDrilich/radio-playlists/main/genres/regional-mexican.m3u"),
    ("Cumbia internacional", "https://raw.githubusercontent.com/AlonDrilich/radio-playlists/main/genres/cumbia.m3u"),
]
TAGS = ["cumbia", "regional mexicano", "regional-mexican", "grupera", "norteno", "norteño", "banda", "ranchera", "mariachi", "corridos", "duranguense", "sierreño", "sierreno"]

GENRES = [
    ("Cumbia", ["cumbia", "sonidera", "sonidero"]),
    ("Banda", ["banda sinaloense", "banda"]),
    ("Grupera", ["grupera", "grupero", "gruperas"]),
    ("Norteño", ["norteno", "norteño", "norteña", "nortena"]),
    ("Ranchera y Mariachi", ["ranchera", "mariachi", "ranchero"]),
    ("Corridos", ["corridos", "corrido tumbado", "corridos tumbados"]),
    ("Sierreño", ["sierreño", "sierreno"]),
    ("Duranguense", ["duranguense"]),
    ("Regional Mexicano", ["regional mexicano", "regional-mexican", "regional mexican", "regional"]),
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

MX_STATES = {
    "aguascalientes": "Aguascalientes",
    "baja california": "Baja California",
    "baja california norte": "Baja California",
    "baja california sur": "Baja California Sur",
    "campeche": "Campeche",
    "chiapas": "Chiapas",
    "chihuahua": "Chihuahua",
    "coahuila": "Coahuila",
    "coahuila de zaragoza": "Coahuila",
    "colima": "Colima",
    "ciudad de mexico": "Ciudad de México",
    "ciudad de méxico": "Ciudad de México",
    "cdmx": "Ciudad de México",
    "distrito federal": "Ciudad de México",
    "df": "Ciudad de México",
    "durango": "Durango",
    "estado de mexico": "Estado de México",
    "estado de méxico": "Estado de México",
    "mexico": "Estado de México",
    "méxico": "Estado de México",
    "guanajuato": "Guanajuato",
    "guerrero": "Guerrero",
    "hidalgo": "Hidalgo",
    "jalisco": "Jalisco",
    "michoacan": "Michoacán",
    "michoacán": "Michoacán",
    "michoacan de ocampo": "Michoacán",
    "morelos": "Morelos",
    "nayarit": "Nayarit",
    "nuevo leon": "Nuevo León",
    "nuevo león": "Nuevo León",
    "oaxaca": "Oaxaca",
    "puebla": "Puebla",
    "queretaro": "Querétaro",
    "querétaro": "Querétaro",
    "quintana roo": "Quintana Roo",
    "san luis potosi": "San Luis Potosí",
    "san luis potosí": "San Luis Potosí",
    "sinaloa": "Sinaloa",
    "sonora": "Sonora",
    "tabasco": "Tabasco",
    "tamaulipas": "Tamaulipas",
    "tlaxcala": "Tlaxcala",
    "veracruz": "Veracruz",
    "veracruz de ignacio de la llave": "Veracruz",
    "yucatan": "Yucatán",
    "yucatán": "Yucatán",
    "zacatecas": "Zacatecas",
    "agu": "Aguascalientes", "ags": "Aguascalientes",
    "bc": "Baja California", "bcn": "Baja California",
    "bcs": "Baja California Sur", "camp": "Campeche",
    "chps": "Chiapas", "chih": "Chihuahua", "coah": "Coahuila",
    "col": "Colima", "cdmx": "Ciudad de México", "df": "Ciudad de México",
    "dgo": "Durango", "edomex": "Estado de México", "mex": "Estado de México",
    "gto": "Guanajuato", "gro": "Guerrero", "hgo": "Hidalgo",
    "jal": "Jalisco", "mich": "Michoacán", "mor": "Morelos",
    "nay": "Nayarit", "nl": "Nuevo León", "nle": "Nuevo León",
    "oax": "Oaxaca", "pue": "Puebla", "qro": "Querétaro",
    "qroo": "Quintana Roo", "slp": "San Luis Potosí", "sin": "Sinaloa",
    "son": "Sonora", "tab": "Tabasco", "tamps": "Tamaulipas",
    "tlax": "Tlaxcala", "ver": "Veracruz", "yuc": "Yucatán",
    "zac": "Zacatecas",
}

CITY_TO_STATE = {
    "aguascalientes": "Aguascalientes", "mexicali": "Baja California",
    "tijuana": "Baja California", "ensenada": "Baja California",
    "la paz": "Baja California Sur", "san jose del cabo": "Baja California Sur",
    "campeche": "Campeche", "tuxtla gutierrez": "Chiapas",
    "tapachula": "Chiapas", "comitan": "Chiapas", "comitan de dominguez": "Chiapas",
    "san cristobal de las casas": "Chiapas", "chihuahua": "Chihuahua",
    "ciudad juarez": "Chihuahua", "saltillo": "Coahuila", "torreon": "Coahuila",
    "colima": "Colima", "manzanillo": "Colima", "ciudad de mexico": "Ciudad de México",
    "durango": "Durango", "lerdo": "Durango", "toluca": "Estado de México",
    "ecatepec": "Estado de México", "naucalpan": "Estado de México",
    "leon": "Guanajuato", "guanajuato": "Guanajuato", "celaya": "Guanajuato",
    "acapulco": "Guerrero", "chilpancingo": "Guerrero", "pachuca": "Hidalgo",
    "tulancingo": "Hidalgo", "guadalajara": "Jalisco", "zapopan": "Jalisco",
    "puerto vallarta": "Jalisco", "morelia": "Michoacán", "uruapan": "Michoacán",
    "cuernavaca": "Morelos", "tepic": "Nayarit", "monterrey": "Nuevo León",
    "san nicolas de los garza": "Nuevo León", "oaxaca": "Oaxaca",
    "heroica puebla de zaragoza": "Puebla", "puebla": "Puebla",
    "queretaro": "Querétaro", "cancun": "Quintana Roo", "chetumal": "Quintana Roo",
    "playa del carmen": "Quintana Roo", "san luis potosi": "San Luis Potosí",
    "culiacan": "Sinaloa", "mazatlan": "Sinaloa", "los mochis": "Sinaloa",
    "hermosillo": "Sonora", "ciudad obregon": "Sonora", "villahermosa": "Tabasco",
    "tampico": "Tamaulipas", "reynosa": "Tamaulipas", "ciudad victoria": "Tamaulipas",
    "tlaxcala": "Tlaxcala", "veracruz": "Veracruz", "xalapa": "Veracruz",
    "coatzacoalcos": "Veracruz", "poza rica": "Veracruz", "merida": "Yucatán",
    "valladolid": "Yucatán", "zacatecas": "Zacatecas",
}

def norm(value):
    value = unicodedata.normalize("NFKD", str(value or "").casefold())
    return re.sub(r"[^a-z0-9]+", " ", "".join(c for c in value if not unicodedata.combining(c))).strip()

def clean_url(url):
    url = (url or "").strip()
    if not url.startswith(("http://", "https://")):
        return ""
    p = urlsplit(url)
    if not p.hostname or p.username or p.password:
        return ""
    return urlunsplit((p.scheme.lower(), p.netloc.lower(), p.path, p.query, ""))

def canonical_state(value, country_code="MX"):
    raw = (value or "").strip()
    if not raw:
        return "Estado no identificado" if (country_code or "").upper() == "MX" else "Ubicación no especificada"
    if (country_code or "").upper() != "MX":
        return raw
    key = norm(raw)
    return MX_STATES.get(key, "Estado no identificado")

CITY_TO_STATE.update({
    "campeche": "Campeche", "tuxtla gutierrez": "Chiapas", "tapachula": "Chiapas",
    "comitan": "Chiapas", "comitan de dominguez": "Chiapas",
    "san cristobal de las casas": "Chiapas", "ciudad juarez": "Chihuahua", "juarez": "Chihuahua",
    "delicias": "Chihuahua", "saltillo": "Coahuila", "torreon": "Coahuila",
    "monclova": "Coahuila", "piedras negras": "Coahuila", "gomez palacio": "Durango",
    "ecatepec": "Estado de México", "naucalpan": "Estado de México",
    "tlalnepantla": "Estado de México", "nezahualcoyotl": "Estado de México", "metepec": "Estado de México",
    "celaya": "Guanajuato", "irapuato": "Guanajuato", "silao": "Guanajuato",
    "chilpancingo": "Guerrero", "iguala": "Guerrero", "tulancingo": "Hidalgo",
    "zapopan": "Jalisco", "puerto vallarta": "Jalisco", "uruapan": "Michoacán",
    "zamora": "Michoacán", "cuautla": "Morelos", "san nicolas de los garza": "Nuevo León",
    "juchitan": "Oaxaca", "salina cruz": "Oaxaca", "tuxtepec": "Oaxaca",
    "tehuacan": "Puebla", "san juan del rio": "Querétaro", "cancun": "Quintana Roo",
    "chetumal": "Quintana Roo", "playa del carmen": "Quintana Roo",
    "ciudad valles": "San Luis Potosí", "san luis": "San Luis Potosí",
    "culiacan": "Sinaloa", "mazatlan": "Sinaloa", "los mochis": "Sinaloa",
    "guaymas": "Sonora", "ciudad obregon": "Sonora", "nogales": "Sonora", "navajoa": "Sonora",
    "cardenas": "Tabasco", "comalcalco": "Tabasco", "tampico": "Tamaulipas",
    "reynosa": "Tamaulipas", "matamoros": "Tamaulipas", "nuevo laredo": "Tamaulipas",
    "apizaco": "Tlaxcala", "xalapa": "Veracruz", "coatzacoalcos": "Veracruz",
    "poza rica": "Veracruz", "cordoba": "Veracruz", "orizaba": "Veracruz",
    "tuxpan": "Veracruz", "valladolid": "Yucatán", "progreso": "Yucatán", "fresnillo": "Zacatecas",
})

CITY_LABELS = {
    "aguascalientes": "Aguascalientes", "mexicali": "Mexicali", "tijuana": "Tijuana",
    "ensenada": "Ensenada", "la paz": "La Paz", "san jose del cabo": "San José del Cabo",
    "campeche": "Campeche", "tuxtla gutierrez": "Tuxtla Gutiérrez",
    "tapachula": "Tapachula", "comitan": "Comitán", "comitan de dominguez": "Comitán",
    "san cristobal de las casas": "San Cristóbal de las Casas", "chihuahua": "Chihuahua",
    "ciudad juarez": "Ciudad Juárez", "juarez": "Ciudad Juárez", "delicias": "Delicias",
    "saltillo": "Saltillo", "torreon": "Torreón", "monclova": "Monclova",
    "piedras negras": "Piedras Negras", "colima": "Colima", "manzanillo": "Manzanillo",
    "ciudad de mexico": "Ciudad de México", "mexico city": "Ciudad de México", "cdmx": "Ciudad de México",
    "durango": "Durango", "gomez palacio": "Gómez Palacio", "toluca": "Toluca",
    "ecatepec": "Ecatepec", "naucalpan": "Naucalpan", "tlalnepantla": "Tlalnepantla",
    "nezahualcoyotl": "Nezahualcóyotl", "metepec": "Metepec", "leon": "León",
    "guanajuato": "Guanajuato", "celaya": "Celaya", "irapuato": "Irapuato",
    "acapulco": "Acapulco", "chilpancingo": "Chilpancingo", "iguala": "Iguala",
    "pachuca": "Pachuca", "tulancingo": "Tulancingo", "guadalajara": "Guadalajara",
    "zapopan": "Zapopan", "puerto vallarta": "Puerto Vallarta", "morelia": "Morelia",
    "uruapan": "Uruapan", "zamora": "Zamora", "cuernavaca": "Cuernavaca",
    "cuautla": "Cuautla", "tepic": "Tepic", "monterrey": "Monterrey",
    "san nicolas de los garza": "San Nicolás de los Garza", "oaxaca": "Oaxaca",
    "juchitan": "Juchitán", "salina cruz": "Salina Cruz", "puebla": "Puebla",
    "tehuacan": "Tehuacán", "queretaro": "Querétaro", "san juan del rio": "San Juan del Río",
    "cancun": "Cancún", "chetumal": "Chetumal", "playa del carmen": "Playa del Carmen",
    "san luis potosi": "San Luis Potosí", "san luis": "San Luis Potosí",
    "culiacan": "Culiacán", "mazatlan": "Mazatlán", "los mochis": "Los Mochis",
    "hermosillo": "Hermosillo", "ciudad obregon": "Ciudad Obregón", "nogales": "Nogales",
    "villahermosa": "Villahermosa", "tampico": "Tampico", "reynosa": "Reynosa",
    "matamoros": "Matamoros", "ciudad victoria": "Ciudad Victoria", "tlaxcala": "Tlaxcala",
    "apizaco": "Apizaco", "veracruz": "Veracruz", "xalapa": "Xalapa",
    "coatzacoalcos": "Coatzacoalcos", "poza rica": "Poza Rica", "cordoba": "Córdoba",
    "orizaba": "Orizaba", "merida": "Mérida", "valladolid": "Valladolid",
    "zacatecas": "Zacatecas", "fresnillo": "Fresnillo",
}

def infer_city_state(name, state, city, country_code="MX"):
    if (country_code or "").upper() != "MX":
        return state, city
    current_state = state if state and state != "Estado no identificado" else ""
    city_key = norm(city)
    if city_key in CITY_TO_STATE:
        inferred = CITY_TO_STATE[city_key]
        if not current_state:
            current_state = inferred
        return canonical_state(current_state, "MX"), city or CITY_LABELS.get(city_key, city)
    name_key = norm(name)
    for alias in sorted(CITY_TO_STATE, key=len, reverse=True):
        if re.search(r"(?<![a-z0-9])" + re.escape(alias) + r"(?![a-z0-9])", name_key):
            inferred = CITY_TO_STATE[alias]
            if not current_state or current_state == inferred:
                current_state = inferred
                city = CITY_LABELS.get(alias, alias.title())
                break
    return canonical_state(current_state, "MX"), city

def split_city_state(city, state, country_code="MX"):
    city = (city or "").strip()
    state = (state or "").strip()
    if (country_code or "").upper() == "MX" and not state and "," in city:
        parts = [p.strip() for p in city.split(",") if p.strip()]
        if len(parts) > 1 and norm(parts[-1]) in MX_STATES:
            state = parts[-1]
            city = ", ".join(parts[:-1])
    if (not state and (country_code or "").upper() == "MX"):
        state = CITY_TO_STATE.get(norm(city), "")
    return canonical_state(state, country_code), city

def extinf(line):
    attrs = {k.lower(): v for k, v in re.findall(r'([\w-]+)="([^"]*)"', line)}
    title = line.rsplit(",", 1)[-1].strip() if "," in line else attrs.get("tvg-name", "")
    return attrs, title

def parse_m3u(content, source_label):
    rows, pending = [], None
    for raw in content.replace("\ufeff", "").splitlines():
        line = raw.strip()
        if line.upper().startswith("#EXTINF"):
            pending = extinf(line)
        elif line and not line.startswith("#") and pending:
            attrs, name = pending
            code = (attrs.get("tvg-countrycode") or attrs.get("countrycode") or ("MX" if source_label == "México" else "")).upper()
            raw_country = attrs.get("tvg-country") or attrs.get("country") or ("México" if source_label == "México" else "")
            state, city = split_city_state(attrs.get("tvg-city", ""), attrs.get("tvg-state", ""), code or ("MX" if norm(raw_country) in ("mexico", "méxico") else ""))
            state, city = infer_city_state(name, state, city, code or ("MX" if norm(raw_country) in ("mexico", "méxico") else ""))
            rows.append({
                "name": name or attrs.get("tvg-name") or "Estación sin nombre",
                "url": clean_url(line),
                "tags": attrs.get("group-title", ""),
                "city": city,
                "state": state,
                "country": raw_country,
                "countrycode": code,
                "source": source_label,
                "votes": 0,
                "verified": False,
            })
            pending = None
    return rows

def from_rb(station, source):
    if station.get("lastcheckok") != 1:
        return None
    url = clean_url(station.get("url_resolved") or station.get("url"))
    if not url:
        return None
    code = (station.get("countrycode") or "").upper()
    state, city = split_city_state(station.get("city") or "", station.get("state") or "", code)
    state, city = infer_city_state(station.get("name") or "", state, city, code)
    return {
        "name": station.get("name") or "Estación sin nombre",
        "url": url,
        "tags": station.get("tags") or "",
        "city": city,
        "state": state,
        "country": station.get("country") or "",
        "countrycode": code,
        "source": source,
        "votes": int(station.get("votes") or 0),
        "verified": True,
    }

def fetch_rb(path, label):
    response = S.get(BASE + path, timeout=18)
    response.raise_for_status()
    return [item for raw in response.json() if (item := from_rb(raw, label))]

def genre(station):
    text = norm((station.get("tags") or "") + " " + (station.get("name") or ""))
    for label, words in GENRES:
        if any(norm(word) in text for word in words):
            return label
    return "Música Variada"

def country_name(station):
    code = (station.get("countrycode") or "").upper()
    raw = (station.get("country") or "").strip()
    if code == "MX" or norm(raw) in ("mexico", "méxico"):
        return "México"
    return raw or {
        "US": "Estados Unidos", "GT": "Guatemala", "SV": "El Salvador",
        "HN": "Honduras", "NI": "Nicaragua", "CR": "Costa Rica",
        "PA": "Panamá", "CO": "Colombia", "VE": "Venezuela",
        "EC": "Ecuador", "PE": "Perú", "BO": "Bolivia", "PY": "Paraguay",
        "AR": "Argentina", "CL": "Chile", "UY": "Uruguay",
        "DO": "República Dominicana", "PR": "Puerto Rico", "CU": "Cuba",
        "ES": "España",
    }.get(code, code or "País no especificado")

def looks_like_html(sample):
    head = sample.lstrip()[:256].lower()
    return head.startswith((b"<!doctype html", b"<html", b"<head", b"<body", b"<?xml")) or b"<html" in head

def binary_probe(url):
    try:
        with requests.get(
            url,
            headers={"Range": "bytes=0-4095", "Icy-MetaData": "0", "User-Agent": "Mozilla/5.0 MexicoTV-RadioCheck/2.0"},
            stream=True,
            timeout=TIMEOUT,
            allow_redirects=True,
        ) as response:
            if response.status_code not in (200, 206):
                return False
            content_type = (response.headers.get("Content-Type") or "").lower()
            if "text/html" in content_type or "application/json" in content_type:
                return False
            sample = next(response.iter_content(chunk_size=4096), b"")
            return bool(sample) and not looks_like_html(sample)
    except requests.RequestException:
        return False

def probe_stream(url, depth=0):
    """Confirm that the URL returns audio/binary data or an HLS playlist with a reachable media segment."""
    if depth > 2:
        return False
    try:
        with requests.get(
            url,
            headers={"Range": "bytes=0-8191", "Icy-MetaData": "0", "User-Agent": "Mozilla/5.0 MexicoTV-RadioCheck/2.0"},
            stream=True,
            timeout=TIMEOUT,
            allow_redirects=True,
        ) as response:
            if response.status_code not in (200, 206):
                return False
            content_type = (response.headers.get("Content-Type") or "").lower()
            if "text/html" in content_type or "application/json" in content_type:
                return False
            sample = next(response.iter_content(chunk_size=8192), b"")
            if not sample or looks_like_html(sample):
                return False
            is_playlist = (
                "mpegurl" in content_type
                or urlsplit(response.url).path.lower().endswith(".m3u8")
                or sample.lstrip().startswith(b"#EXTM3U")
            )
            if not is_playlist:
                return True
            text = sample.decode("utf-8", errors="ignore")
            candidate = next((line.strip() for line in text.splitlines()
                              if line.strip() and not line.lstrip().startswith("#")), "")
            if not candidate:
                return False
            media_url = urljoin(response.url, candidate)
            if urlsplit(media_url).path.lower().endswith((".m3u8", ".m3u")):
                return probe_stream(media_url, depth + 1)
            return binary_probe(media_url)
    except requests.RequestException:
        return False

def probe_with_retry(station):
    url = station["url"]
    for attempt in range(2):
        if probe_stream(url):
            return "active"
    return "unavailable"

def safe_attr(value):
    return re.sub(r'["\r\n]+', " ", str(value or "")).strip()

def main():
    stations = []
    try:
        mx = fetch_rb(
            "/json/stations/bycountrycodeexact/MX?hidebroken=true&order=votes&reverse=true&limit=10000",
            "Radio Browser México",
        )
        stations.extend(mx)
        print(f"Radio Browser México con lastcheckok=1: {len(mx)}", flush=True)
    except Exception as exc:
        print(f"AVISO Radio Browser México: {exc}", file=sys.stderr)

    for tag in TAGS:
        try:
            found = fetch_rb(
                f"/json/stations/bytag/{requests.utils.quote(tag)}?hidebroken=true&order=votes&reverse=true&limit=5000",
                f"Radio Browser género: {tag}",
            )
            stations.extend(item for item in found if genre(item) in {"Cumbia", "Banda", "Grupera", "Norteño", "Ranchera y Mariachi", "Corridos", "Sierreño", "Duranguense", "Regional Mexicano"})
        except Exception as exc:
            print(f"AVISO etiqueta {tag}: {exc}", file=sys.stderr)

    for label, source_url in SOURCES:
        try:
            response = S.get(source_url, timeout=18)
            response.raise_for_status()
            found = parse_m3u(response.text, label)
            stations.extend(found)
            print(f"{label}: {len(found)} entradas M3U", flush=True)
        except Exception as exc:
            print(f"AVISO fuente {label}: {exc}", file=sys.stderr)

    # URL deduplication, preferring verified Radio Browser metadata and richer locations.
    unique = {}
    for station in stations:
        url = clean_url(station.get("url"))
        name = (station.get("name") or "").strip()
        if not url or not name:
            continue
        station["url"] = url
        old = unique.get(url)
        score = (
            bool(station.get("verified")),
            bool(station.get("state") and station.get("state") != "Estado no identificado"),
            bool(station.get("city")),
            bool(station.get("country") or station.get("countrycode")),
            int(station.get("votes") or 0),
        )
        old_score = (
            bool(old.get("verified")),
            bool(old.get("state") and old.get("state") != "Estado no identificado"),
            bool(old.get("city")),
            bool(old.get("country") or old.get("countrycode")),
            int(old.get("votes") or 0),
        ) if old else None
        if old is None or score > old_score:
            unique[url] = station

    # Same station/name/location mirrored on different hosts: keep one best candidate.
    by_identity = {}
    for station in unique.values():
        identity = "|".join((
            norm(station["name"]),
            (station.get("countrycode") or "").upper(),
            norm(station.get("state")),
            norm(station.get("city")),
        ))
        if not station.get("city") and not station.get("state"):
            identity += "|" + station["url"]
        old = by_identity.get(identity)
        score = (bool(station.get("verified")), int(station.get("votes") or 0))
        old_score = (bool(old.get("verified")), int(old.get("votes") or 0)) if old else None
        if old is None or score > old_score:
            by_identity[identity] = station

    candidates = list(by_identity.values())
    print(f"Únicas antes de prueba individual: {len(candidates)}", flush=True)
    results = {}
    with ThreadPoolExecutor(max_workers=MAX_WORKERS) as pool:
        futures = {pool.submit(probe_with_retry, station): station["url"] for station in candidates}
        for future in as_completed(futures):
            url = futures[future]
            try:
                results[url] = future.result()
            except Exception:
                results[url] = "unavailable"

    active, review = [], []
    for station in candidates:
        status = results.get(station["url"], "unavailable")
        if status == "active":
            active.append(station)
        else:
            review.append((station, status))

    active.sort(key=lambda item: (
        norm(genre(item)),
        norm(country_name(item)),
        norm(item.get("state")),
        norm(item.get("city")),
        norm(item.get("name")),
    ))

    lines = [
        "#EXTM3U",
        f"# Generado: {datetime.now(timezone.utc).isoformat()}",
        "# Alcance: México + emisoras internacionales de Cumbia y Regional Mexicano",
        "# Solo se publican señales con respuesta binaria/audio o HLS y segmento reproducible.",
        "# tvg-state y tvg-city se guardan por separado para filtros territoriales.",
    ]
    for station in active:
        g = genre(station)
        country = country_name(station)
        code = (station.get("countrycode") or "").upper()
        state = station.get("state") or ("Estado no identificado" if code == "MX" else "Ubicación no especificada")
        city = station.get("city") or ""
        name = re.sub(r'[,\r\n"]+', " ", str(station.get("name") or "Estación")).strip() or "Estación"
        group = safe_attr(f"{g} | {country} | {state}")
        lines.append(
            f'#EXTINF:-1 radio="true" tvg-name="{name}" tvg-country="{safe_attr(country)}" '
            f'tvg-countrycode="{safe_attr(code.lower())}" tvg-state="{safe_attr(state)}" '
            f'tvg-city="{safe_attr(city)}" group-title="{group}",{name}'
        )
        lines.append(station["url"])

    if not active:
        raise RuntimeError("No se confirmó ninguna señal; se cancela para no reemplazar el catálogo válido por uno vacío.")

    with open("radio-mexico.m3u", "w", encoding="utf-8", newline="\n") as output:
        output.write("\n".join(lines) + "\n")

    with open("radio-mexico-revision.csv", "w", encoding="utf-8-sig", newline="") as output:
        writer = csv.writer(output)
        writer.writerow(["nombre", "pais", "estado", "ciudad", "genero", "url", "resultado"])
        for station, status in review:
            writer.writerow([
                station.get("name", ""),
                country_name(station),
                station.get("state", ""),
                station.get("city", ""),
                genre(station),
                station.get("url", ""),
                status,
            ])

    state_counts = {}
    genre_counts = {}
    for station in active:
        if (station.get("countrycode") or "").upper() == "MX":
            state = station.get("state") or "Estado no identificado"
            state_counts[state] = state_counts.get(state, 0) + 1
        label = genre(station)
        genre_counts[label] = genre_counts.get(label, 0) + 1

    print(f"PUBLICADAS: {len(active)} | PENDIENTES/NO CONFIRMADAS: {len(review)}", flush=True)
    print(f"Estados mexicanos con emisoras confirmadas: {len([s for s in state_counts if s != 'Estado no identificado'])}", flush=True)
    print("Por estado: " + "; ".join(f"{k}={v}" for k, v in sorted(state_counts.items())), flush=True)
    print("Por género: " + "; ".join(f"{k}={v}" for k, v in sorted(genre_counts.items())), flush=True)

if __name__ == "__main__":
    main()
