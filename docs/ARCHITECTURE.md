# معماری

## بررسی دو مخزن
**۱. موتور (xash3d-fwgs):** `engine/` (هسته، کلاینت، سرور، platform)، `filesystem/`، `ref/` (رندرها)، `public/`، `3rdparty/`. در اندروید با waf و از طریق پشتیبانی ninja در AGP ساخته می‌شود و `libxash.so` را `SDLActivity` اجرا می‌کند.

**۲. کلاینت (cs16-client):** `cl_dll/` (HUD و پیش‌بینی سلاح)، `3rdparty/mainui_cpp` (منو)، `3rdparty/ReGameDLL_CS` (سرور بازی)، `3rdparty/yapb` (ربات). با CMake ساخته می‌شود. نسخه اندروید رسمی آن فقط Launcher است و به اپ جداگانه Xash3D نیاز دارد؛ XTM این وابستگی را حذف می‌کند.

**۳. کنترل لمسی اصلی:** `engine/client/input/in_touch.c`. XTM آن را حذف نمی‌کند و فقط با `touch_enable 0` خاموشش می‌کند. لمس منوها همچنان به موتور می‌رسد.

**۴. مسیر ورودی:** رویدادهای SDL ← `Key_Event` / حرکت موس ← bindها ← فرمان‌های `+forward`، `+attack` و… . حرکت و نگاه آنالوگ در `IN_CollectInput` (`input.c`) جمع می‌شود.

**۵. افزودن کنترل بدون خراب کردن سیستم اصلی:** یک فایل جدید `platform/android/xtm_bridge.c` و دو فراخوانی کوچک در `input.c` (`patches/xash3d-xtm-bridge.patch`). Thread رابط کاربری فقط در صف (با mutex) می‌نویسد؛ Thread موتور آن را با `Cbuf_AddText` و `Key_Event` اجرا می‌کند. دکمه‌های نگه‌داشته‌شده ردیابی می‌شوند تا همیشه قابل آزادسازی باشند.

**۶. وابستگی‌های Native:** SDL2 2.32.10، زیرماژول‌های موتور (opus، opusfile، ogg، vorbis، mpg123، mbedtls، bzip2، libbacktrace، nanogl، gl4es و…)، MiniUTL. FFmpeg اختیاری است و در XTM فعال نیست. configure موتور `hlsdk-portable` را هم دریافت می‌کند.

**۷. بسته‌بندی APK:**
```
lib/<abi>/libSDL2.so libxash.so libref_*.so libfilesystem_stdio.so      ← ماژول :app
lib/<abi>/libclient_… libmenu_… libcs_… libyapb_….so                    ← ماژول :cs16
assets/ (xash-extras)  assets/xtm_extras.pk3 (extras کلاینت + graph ربات)
```
`useLegacyPackaging=true` لازم است، چون موتور کتابخانه‌های بازی را از `nativeLibraryDir` با `dlopen` باز می‌کند (`XASH3D_GAMELIBDIR`).

## لایه XTM (`android/app/src/main/java/io/xtm/cs16`)
| بسته | مسئولیت |
|---|---|
| `core/` | Java خالص و تست‌شده: TouchRouter، پروفایل/JSON، اعتبارسنج فرمان، فایل بازی، کوئری سرور، تنظیمات موتور |
| `game/` | GameActivity (پردازه جدا `:game`)، رسم HUD، ویرایشگر، JNI |
| `ui/` | صفحه‌ها، رنگ‌گزین، ثبت کرش |

رابط کاربری با View و در کد ساخته شده و هیچ کتابخانه AndroidX ندارد.

## داده‌ها
- فایل بازی: `Android/data/io.xtm.cs16*/files/game` (بدون مجوز حافظه؛ **با حذف برنامه پاک می‌شود**)
- پروفایل‌ها: حافظه خصوصی، یک JSON برای هرکدام با `.bak`
- تنظیمات: SharedPreferences
