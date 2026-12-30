import sys
import unittest
from pathlib import Path
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import build_radio_m3u as builder


class FakeResponse:
    def __init__(self, body, content_type, url="https://radio.example/stream", status=200):
        self.body = body
        self.status_code = status
        self.headers = {"Content-Type": content_type}
        self.url = url

    def __enter__(self):
        return self

    def __exit__(self, *args):
        return False

    def iter_content(self, chunk_size=4096):
        yield self.body


class RadioCatalogTests(unittest.TestCase):
    def test_canonical_mexican_states(self):
        self.assertEqual(builder.canonical_state("CDMX", "MX"), "Ciudad de México")
        self.assertEqual(builder.canonical_state("México", "MX"), "Estado de México")
        self.assertEqual(builder.canonical_state("Nuevo León", "MX"), "Nuevo León")

    def test_city_can_supply_known_state(self):
        state, city = builder.split_city_state("Comitán", "", "MX")
        self.assertEqual((state, city), ("Chiapas", "Comitán"))

    def test_legacy_city_state_field_is_split(self):
        state, city = builder.split_city_state("Comitán, Chiapas", "", "MX")
        self.assertEqual((state, city), ("Chiapas", "Comitán"))

    def test_unknown_mexican_state_is_not_fabricated(self):
        self.assertEqual(builder.canonical_state("", "MX"), "Estado no identificado")

    def test_explicit_city_in_station_name_is_classified(self):
        state, city = builder.infer_city_state("Radio Chiapas 93.9 FM Tuxtla Gutiérrez", "Estado no identificado", "", "MX")
        self.assertEqual((state, city), ("Chiapas", "Tuxtla Gutiérrez"))

    def test_regional_music_subgenres_are_separated(self):
        self.assertEqual(builder.genre({"name": "Banda Sinaloense", "tags": ""}), "Banda")
        self.assertEqual(builder.genre({"name": "La Ke Buena", "tags": "grupera"}), "Grupera")
        self.assertEqual(builder.genre({"name": "Cumbia Sonidera", "tags": ""}), "Cumbia")

    def test_m3u_keeps_state_and_city_separate(self):
        source = """#EXTM3U
#EXTINF:-1 radio="true" tvg-country="México" tvg-countrycode="mx" tvg-state="Chiapas" tvg-city="Comitán" group-title="Regional Mexicano | México | Chiapas",Radio de prueba
https://radio.example/audio.mp3
"""
        rows = builder.parse_m3u(source, "México")
        self.assertEqual(len(rows), 1)
        self.assertEqual(rows[0]["state"], "Chiapas")
        self.assertEqual(rows[0]["city"], "Comitán")
        self.assertEqual(rows[0]["name"], "Radio de prueba")

    def test_m3u_legacy_location_is_split(self):
        source = """#EXTINF:-1 tvg-country="México" tvg-city="Comitán, Chiapas" group-title="Cumbia | México | Comitán, Chiapas",Radio antigua
https://radio.example/audio.mp3
"""
        rows = builder.parse_m3u(source, "México")
        self.assertEqual(rows[0]["state"], "Chiapas")
        self.assertEqual(rows[0]["city"], "Comitán")

    def test_hls_requires_a_reachable_segment(self):
        playlist = FakeResponse(
            b"#EXTM3U\n#EXTINF:10,Audio\nsegment.ts\n",
            "application/vnd.apple.mpegurl",
            "https://radio.example/live/index.m3u8",
        )
        segment = FakeResponse(b"\x47\x40\x00\x10" + b"\x00" * 200, "video/mp2t")
        with patch.object(builder.requests, "get", side_effect=[playlist, segment]):
            self.assertTrue(builder.probe_stream("https://radio.example/live/index.m3u8"))

    def test_html_page_is_not_a_radio_signal(self):
        html = FakeResponse(b"<!doctype html><html><body>Listen</body></html>", "text/html")
        with patch.object(builder.requests, "get", return_value=html):
            self.assertFalse(builder.probe_stream("https://radio.example/listen"))


if __name__ == "__main__":
    unittest.main()
