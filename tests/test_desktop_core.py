import datetime
import json
import os
import tempfile
import unittest

from desktop_app import hijri_engine
from desktop_app.hijri_engine import (
    format_full_date,
    get_hijri_date,
    hijri_to_gregorian,
    kuwaiti_gregorian_to_hijri,
    localize_digits,
)
from desktop_app.pray_times import PrayTimes, due_prayer_key
from desktop_app.settings_manager import SettingsManager


class HijriEngineTests(unittest.TestCase):
    @unittest.skipUnless(hijri_engine.HAS_HIJRIDATE, "hijridate is not installed")
    def test_umm_al_qura_date_matches_known_value(self):
        hy, hm, hd, name = get_hijri_date(datetime.date(2026, 12, 16), 0, "ar")
        self.assertEqual((hy, hm, hd), (1448, 7, 7))
        self.assertEqual(name, "رجب")

    def test_day_offset_is_applied(self):
        hy, hm, hd, _ = get_hijri_date(datetime.date(2026, 12, 16), 1, "ar")
        self.assertEqual((hy, hm, hd), (1448, 7, 8))

    @unittest.skipUnless(hijri_engine.HAS_HIJRIDATE, "hijridate is not installed")
    def test_hijri_to_gregorian_matches_known_value(self):
        self.assertEqual(
            hijri_to_gregorian(1448, 7, 7), datetime.date(2026, 12, 16)
        )
        self.assertEqual(
            hijri_to_gregorian(1448, 7, 10, 3), datetime.date(2026, 12, 16)
        )
        self.assertIsNone(hijri_to_gregorian(1445, 8, 30))
        self.assertIsNone(hijri_to_gregorian(1448, 13, 1))

    def test_tabulated_fallback_is_valid_and_close(self):
        self.assertEqual(kuwaiti_gregorian_to_hijri(2026, 12, 16), (1448, 7, 6))
        self.assertEqual(kuwaiti_gregorian_to_hijri(2023, 7, 19), (1445, 1, 1))
        for year in range(2020, 2031):
            for month in (1, 6, 12):
                hy, hm, hd = kuwaiti_gregorian_to_hijri(year, month, 15)
                self.assertTrue(1400 < hy < 1460)
                self.assertTrue(1 <= hm <= 12)
                self.assertTrue(1 <= hd <= 30)

    def test_localize_digits(self):
        self.assertEqual(localize_digits("0123456789", 1), "٠١٢٣٤٥٦٧٨٩")
        self.assertEqual(localize_digits("٠١٢٣٤٥٦٧٨٩", 0), "0123456789")

    @unittest.skipUnless(hijri_engine.HAS_HIJRIDATE, "hijridate is not installed")
    def test_format_full_date_arabic_and_english(self):
        ar = format_full_date(datetime.date(2026, 12, 16), 0, 1, "ar")
        self.assertEqual(ar["day_name"], "الأربعاء")
        self.assertIn("رجب", ar["hijri_formatted"])
        self.assertIn("هـ", ar["hijri_formatted"])
        en = format_full_date(datetime.date(2026, 12, 16), 0, 0, "en")
        self.assertEqual(en["day_name"], "Wednesday")
        self.assertEqual(en["hijri_formatted"], "7 Rajab 1448 AH")


class PrayTimesTests(unittest.TestCase):
    def setUp(self):
        self.calculator = PrayTimes(PrayTimes.MAKKAH)

    def test_riyadh_times_are_ordered(self):
        times = self.calculator.get_times(
            datetime.date(2026, 12, 16), 24.7136, 46.6753, timezone_offset=3
        )
        ordered = [times[key] for key in ("Fajr", "Dhuhr", "Asr", "Maghrib", "Isha")]
        self.assertTrue(all(isinstance(value, float) for value in ordered))
        self.assertEqual(ordered, sorted(ordered))
        self.assertTrue(all(0 <= value < 24 for value in ordered))

    def test_time_formats(self):
        self.assertEqual(self.calculator.format_time(5.110268675623664, PrayTimes.TIME_24), "05:07")
        self.assertEqual(self.calculator.format_time(5.110268675623664, PrayTimes.TIME_12), "05:07 ص")
        self.assertEqual(self.calculator.format_time(17.115740081668243, PrayTimes.TIME_12), "05:07 م")

    def test_hanafi_asr_is_later_than_shafii(self):
        shafii = self.calculator.get_times(
            datetime.date(2026, 12, 16), 24.7136, 46.6753, timezone_offset=3
        )["Asr"]
        self.calculator.asr_juristic = PrayTimes.HANAFI
        hanafi = self.calculator.get_times(
            datetime.date(2026, 12, 16), 24.7136, 46.6753, timezone_offset=3
        )["Asr"]
        self.assertGreater(hanafi, shafii)

    def test_due_prayer_key(self):
        times = {
            "Fajr": 5 + 7 / 60,
            "Dhuhr": 11 + 49 / 60,
            "Asr": 14 + 47 / 60,
            "Maghrib": 17 + 7 / 60,
            "Isha": 18 + 37 / 60,
        }
        self.assertEqual(due_prayer_key(times, 5, 7), "Fajr")
        self.assertEqual(due_prayer_key(times, 17, 7), "Maghrib")
        self.assertIsNone(due_prayer_key(times, 5, 8))
        self.assertIsNone(due_prayer_key({"Fajr": "--:--"}, 5, 0))


class SettingsManagerTests(unittest.TestCase):
    def setUp(self):
        self._tmp = tempfile.TemporaryDirectory()
        self._old_appdata = os.environ.get("APPDATA")
        os.environ["APPDATA"] = self._tmp.name

    def tearDown(self):
        if self._old_appdata is None:
            os.environ.pop("APPDATA", None)
        else:
            os.environ["APPDATA"] = self._old_appdata
        self._tmp.cleanup()

    def test_update_defers_disk_write_until_save(self):
        manager = SettingsManager()
        self.assertFalse(os.path.exists(manager.config_file))

        manager.update("city", "Test City")
        self.assertFalse(os.path.exists(manager.config_file))

        manager.save()
        self.assertTrue(os.path.exists(manager.config_file))
        with open(manager.config_file, "r", encoding="utf-8") as handle:
            saved = json.load(handle)
        self.assertEqual(saved["city"], "Test City")

    def test_set_persists_immediately(self):
        manager = SettingsManager()
        manager.set("language", "en")
        reloaded = SettingsManager()
        self.assertEqual(reloaded.get("language"), "en")
        self.assertFalse(os.path.exists(manager.config_file + ".tmp"))


if __name__ == "__main__":
    unittest.main()
