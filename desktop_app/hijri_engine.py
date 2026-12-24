# -*- coding: utf-8 -*-
"""
محرك حساب وتنسيق التقويم الهجري والميلادي
يدعم تقويم أم القرى، تعديل الأيام (+/-)، وأسماء الشهور، والأرقام العربية المشرقية.
"""

import math
import datetime

try:
    from hijridate import Gregorian as HijriGregorian, Hijri
    HAS_HIJRIDATE = True
except ImportError:
    HAS_HIJRIDATE = False

HIJRI_MONTH_NAMES_AR = [
    "محرم", "صفر", "ربيع الأول", "ربيع الآخر",
    "جمادى الأولى", "جمادى الآخرة", "رجب", "شعبان",
    "رمضان", "شوال", "ذو القعدة", "ذو الحجة"
]

HIJRI_MONTH_NAMES_EN = [
    "Muharram", "Safar", "Rabi' I", "Rabi' II",
    "Jumada I", "Jumada II", "Rajab", "Sha'ban",
    "Ramadan", "Shawwal", "Dhu al-Qi'dah", "Dhu al-Hijjah"
]


GREGORIAN_MONTH_NAMES_EN = [
    "January", "February", "March", "April", "May", "June",
    "July", "August", "September", "October", "November", "December"
]

ENGLISH_DAYS_NAMES = [
    "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"
]

GREGORIAN_MONTH_NAMES_AR = [
    "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
    "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"
]

ARABIC_DAYS_NAMES = [
    "الإثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت", "الأحد"
]

HINDI_DIGITS = {'0': '٠', '1': '١', '2': '٢', '3': '٣', '4': '٤', '5': '٥', '6': '٦', '7': '٧', '8': '٨', '9': '٩'}
WESTERN_DIGITS = {v: k for k, v in HINDI_DIGITS.items()}


def localize_digits(text, style=1):
    """
    style: 1 = أرقام عربية مشرقية (٠-٩)
    style: 0 = أرقام غربية (0-9)
    """
    if text is None:
        return ""
    text = str(text)
    if style == 1:
        for w, h in HINDI_DIGITS.items():
            text = text.replace(w, h)
    else:
        for h, w in WESTERN_DIGITS.items():
            text = text.replace(h, w)
    return text


def _islamic_to_jd(year, month, day):
    """Julian day number for a tabulated Islamic date (Fourmilab calendar conversion)."""
    return (
        day
        + math.ceil(29.5 * (month - 1))
        + (year - 1) * 354
        + math.floor((3 + 11 * year) / 30)
        + 1948439.5
        - 1
    )


def kuwaiti_gregorian_to_hijri(year, month, day):
    """Tabulated (arithmetical) Islamic calendar fallback used when hijridate is unavailable."""
    g_year, g_month = year, month
    if g_month < 3:
        g_year -= 1
        g_month += 12
    a = math.floor(g_year / 100.0)
    b = 2 - a + math.floor(a / 4.0)
    jd = (
        math.floor(365.25 * (g_year + 4716))
        + math.floor(30.6001 * (g_month + 1))
        + day
        + b
        - 1524.5
    )
    jd = math.floor(jd) + 0.5

    year_h = int(math.floor((30 * (jd - 1948439.5) + 10646) / 10631))
    month_h = int(max(
        1,
        min(12, math.ceil((jd - (29 + _islamic_to_jd(year_h, 1, 1))) / 29.5) + 1),
    ))
    day_h = int(math.floor(jd - _islamic_to_jd(year_h, month_h, 1)) + 1)
    return year_h, month_h, day_h


def _jd_to_gregorian(jd):
    """Converts a Julian day number to a Gregorian date (inverse of the JD formula above)."""
    jd = math.floor(jd + 0.5)
    z = jd
    a = z
    if z >= 2299161:
        alpha = math.floor((z - 1867216.25) / 36524.25)
        a = z + 1 + alpha - math.floor(alpha / 4.0)
    b = a + 1524
    c = math.floor((b - 122.1) / 365.25)
    d = math.floor(365.25 * c)
    e = math.floor((b - d) / 30.6001)
    day = int(b - d - math.floor(30.6001 * e))
    month = int(e - 1 if e < 14 else e - 13)
    year = int(c - 4716 if month > 2 else c - 4715)
    return datetime.date(year, month, day)


def _tabulated_hijri_to_gregorian(year, month, day):
    gregorian = _jd_to_gregorian(_islamic_to_jd(year, month, day))
    check = kuwaiti_gregorian_to_hijri(gregorian.year, gregorian.month, gregorian.day)
    if check != (year, month, day):
        return None
    return gregorian


def hijri_to_gregorian(year, month, day, offset_days=0):
    """Converts a Hijri date to Gregorian, or returns None if the date is invalid.

    ``offset_days`` is the same display adjustment used by :func:`get_hijri_date`;
    it is applied in the opposite direction so the conversion agrees with the widgets.
    """
    if month < 1 or month > 12 or day < 1 or day > 30:
        return None
    gregorian = None
    if HAS_HIJRIDATE:
        try:
            g = Hijri(year, month, day).to_gregorian()
            gregorian = datetime.date(g.year, g.month, g.day)
        except OverflowError:
            # Outside the Umm al-Qura range shipped with hijridate; use the tabulated
            # fallback instead.
            gregorian = None
        except ValueError:
            # The date does not exist in the Umm al-Qura calendar.
            return None
        except Exception:
            gregorian = None
    if gregorian is None:
        gregorian = _tabulated_hijri_to_gregorian(year, month, day)
    if gregorian is None:
        return None
    return gregorian - datetime.timedelta(days=offset_days)


def get_hijri_date(g_date=None, offset_days=0, lang="ar"):
    """
    تحويل التاريخ الميلادي إلى هجري مع تطبيق تعديل الأيام (+/-)
    يعيد (year_h, month_h, day_h, month_name_ar)
    """
    if g_date is None:
        g_date = datetime.date.today()
    
    adjusted_date = g_date + datetime.timedelta(days=offset_days)
    
    if HAS_HIJRIDATE:
        try:
            h = HijriGregorian(adjusted_date.year, adjusted_date.month, adjusted_date.day).to_hijri()
            m_name = HIJRI_MONTH_NAMES_AR[h.month - 1] if lang == "ar" else HIJRI_MONTH_NAMES_EN[h.month - 1]
            return h.year, h.month, h.day, m_name
        except Exception:
            pass

    # Fallback to Kuwaiti algorithm
    y, m, d = kuwaiti_gregorian_to_hijri(adjusted_date.year, adjusted_date.month, adjusted_date.day)
    m_name = HIJRI_MONTH_NAMES_AR[m - 1] if 1 <= m <= 12 else ""
    return y, m, d, m_name


def get_day_name(g_date=None, lang="ar"):
    if g_date is None:
        g_date = datetime.date.today()
    if lang == "en":
        return ENGLISH_DAYS_NAMES[g_date.weekday()]
    return ARABIC_DAYS_NAMES[g_date.weekday()]


def format_full_date(g_date=None, offset_days=0, digit_style=1, lang="ar"):
    """تنسيق كامل للتاريخ الهجري والميلادي واليوم"""
    if g_date is None:
        g_date = datetime.date.today()
    
    day_name = get_day_name(g_date, lang)
    hy, hm, hd, hm_name = get_hijri_date(g_date, offset_days, lang)
    
    if lang == "en":
        hijri_str = f"{hd} {hm_name} {hy} AH"
        greg_str = f"{g_date.day} {GREGORIAN_MONTH_NAMES_EN[g_date.month - 1]} {g_date.year}"
    else:
        hijri_str = f"{hd} {hm_name} {hy} هـ"
        greg_str = f"{g_date.day} {GREGORIAN_MONTH_NAMES_AR[g_date.month - 1]} {g_date.year} م"
    
    return {
        "day_name": day_name,
        "hijri_day": localize_digits(hd, digit_style),
        "hijri_month_name": hm_name,
        "hijri_year": localize_digits(hy, digit_style),
        "hijri_formatted": localize_digits(hijri_str, digit_style),
        "greg_day": localize_digits(g_date.day, digit_style),
        "greg_month_name": GREGORIAN_MONTH_NAMES_AR[g_date.month - 1] if lang == "ar" else GREGORIAN_MONTH_NAMES_EN[g_date.month - 1],
        "greg_year": localize_digits(g_date.year, digit_style),
        "greg_formatted": localize_digits(greg_str, digit_style),
    }
