# مجوزها و وابستگی‌ها

کد XTM (از جمله `xtm_bridge.c`) تحت **GPL-3.0-or-later** است (فایل `LICENSE`).

| جزء | مجوز | یادداشت |
|---|---|---|
| Xash3D FWGS | GPL-3.0-or-later | `GameActivity` بخش‌هایی از رفتار `XashActivity` را بازنویسی کرده؛ `run-python` و Gradle wrapper از همان مخزن |
| CS16Client | GPL-2.0-or-later + استثنای اتصال به موتور/MOD های Valve | شامل کد مشتق از Half-Life SDK که شرایط Valve بر آن حاکم است |
| mainui_cpp | GPL-2.0-or-later | |
| ReGameDLL_CS | MIT (`LICENSE`, `LICENSE-TRANSITION.md`) | حاصل مهندسی معکوس سرور CS؛ پیش از انتشار عمومی در نظر بگیرید |
| YaPB | Unlicense | graph ها از مخزن yapb/graph؛ مجوز آن مخزن جداگانه بررسی نشده |
| SDL2 | zlib | |
| opus, ogg, vorbis, opusfile, mpg123, mbedtls, bzip2, nanogl, gl4es, libbacktrace, xash-extras, cs16client-extras و… | هرکدام طبق فایل مجوز خود | پس از `fetch-upstream.sh` داخل پوشه‌هایشان؛ تک‌تک ممیزی نشده‌اند |
| Gradle Wrapper | Apache-2.0 | |

## تغییرات روی پروژه‌های متن‌باز
- Xash3D FWGS: فقط `patches/xash3d-xtm-bridge.patch` (فایل جدید + دو hook در `engine/client/input/input.c`).
- CS16Client: بدون تغییر.

## انتشار APK
طبق GPL، همراه هر APK منتشرشده باید سورس متناظر (این مخزن + commitهای `upstream.env`) در دسترس باشد.

Counter-Strike و Half-Life متعلق به Valve هستند. هیچ محتوای بازی توزیع نمی‌شود.
