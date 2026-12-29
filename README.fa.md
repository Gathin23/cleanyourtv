<div dir="rtl" lang="fa" align="right">

<p align="center"><a href="https://cleanyour.tv"><img src="https://raw.githubusercontent.com/Gathin23/cleanyourtv/main/docs/banner.png" alt="CleanYourTV — صفحه اصلی تمیز و بدون تبلیغ برای تلویزیون" width="800"></a></p>

<p align="center" dir="ltr"><a href="README.md">English</a> · <a href="README.he.md" lang="he" dir="rtl">עברית</a> · <a href="README.zh-CN.md">简体中文</a> · <a href="README.zh-TW.md">正體中文</a> · <a href="README.vi.md">Tiếng Việt</a> · <a href="README.ja.md">日本語</a> · <a href="README.it.md">Italiano</a> · <a href="README.pt-BR.md">Português</a> · <a href="README.nl.md">Nederlands</a> · <a href="README.de.md">Deutsch</a> · <a href="README.uk.md">Українська</a> · <a href="README.tr.md">Türkçe</a> · <a href="README.uz.md">Oʻzbekcha</a> · <a href="README.fr.md">Français</a> · <a href="README.es.md">Español</a> · <a href="README.el.md">Ελληνικά</a> · <a href="README.th.md">ภาษาไทย</a> · <a href="README.bn.md">বাংলা</a> · <a href="README.hu.md">Magyar</a> · <strong lang="fa" dir="rtl">فارسی</strong></p>

<p align="center">
  <a href="https://github.com/Gathin23/cleanyourtv/stargazers"><img src="https://img.shields.io/github/stars/Gathin23/cleanyourtv?style=flat&cacheSeconds=1800&color=cfffcf&labelColor=15181e" alt="ستاره‌ها در GitHub"></a>
  <a href="https://github.com/Gathin23/cleanyourtv/pulls?q=is%3Amerged"><img src="https://img.shields.io/github/issues-search?query=repo%3AGathin23%2Fcleanyourtv%20is%3Apr%20is%3Amerged&style=flat&cacheSeconds=1800&label=merged%20PRs&color=cfffcf&labelColor=15181e" alt="درخواست‌های ادغام‌شده"></a>
  <a href="https://github.com/Gathin23/cleanyourtv/network/members"><img src="https://img.shields.io/github/forks/Gathin23/cleanyourtv?style=flat&cacheSeconds=1800&color=cfffcf&labelColor=15181e" alt="فورک‌ها"></a>
  <a href="https://github.com/Gathin23/cleanyourtv/graphs/contributors"><img src="https://img.shields.io/github/contributors/Gathin23/cleanyourtv?style=flat&cacheSeconds=1800&color=cfffcf&labelColor=15181e" alt="مشارکت‌کنندگان"></a>
  <a href="https://buymeacoffee.com/gathint"><img src="https://img.shields.io/badge/support-%E2%9D%A4-ff5e8a?style=flat&labelColor=15181e" alt="حمایت از پروژه"></a>
  <a href="https://www.producthunt.com/products/cleanyourtv"><img src="https://img.shields.io/badge/Product%20Hunt-upvote%20%E2%96%B2-da552f?style=flat&logo=producthunt&logoColor=white&labelColor=15181e" alt="CleanYourTV در Product Hunt"></a>
</p>

<p align="center">
  <a href="https://trendshift.io/repositories/310225"><img src="docs/trending-badge.png" alt="رتبه اول در Trendshift" width="360"></a>
</p>

## از کجا شروع کنم؟

| چه دارید | کجا بروید |
|---:|---:|
| **Android TV یا Google TV** | [شروع سریع](#شروع-سریع) — یک دستیار کدنویسی کل کار را در حدود ۱۵ دقیقه انجام می‌دهد. |
| **Samsung، LG، Roku، Vizio یا Hisense VIDAA** | این پروژه روی این سیستم‌ها کار نمی‌کند، ولی ردیابی را می‌توانید با خود ریموت خاموش کنید. [راهنمای هر سیستم](https://cleanyour.tv/not-android) |
| **فقط گوشی یا کامپیوتر، بدون دستیار کدنویسی** | [اپ‌های جامعه کاربران](https://cleanyour.tv/app) برای گوشی‌های اندرویدی، Mac و Windows. |
| **اول می‌خواهید نتیجه را ببینید** | [نتیجه کار](#نتیجه-کار) — اسکرین‌شات‌هایی از صفحه اصلی جدید. |

سایت رسمی پروژه [cleanyour.tv](https://cleanyour.tv) است، در کنار همین مخزن. دامنه‌های cleanyourtv.com و clean-your-tv.net ربطی به این پروژه ندارند و پروژه هیچ اپی در فروشگاه‌های اپلیکیشن منتشر نکرده است. [جزئیات](https://github.com/Gathin23/cleanyourtv/issues/1004)

[روش کار](#روش-کار) · [شروع سریع](#شروع-سریع) · [نتیجه کار](#نتیجه-کار) · [سازگاری با تلویزیون](#سازگاری-با-تلویزیون) · [نصب دستی](#نصب-دستی) · [لانچر](#لانچر) · [بازگردانی](#بازگردانی-تلویزیون) · [آپدیت فریمور](#بعد-از-آپدیت-فریمور) · [سوالات متداول](#سوالات-متداول) · [مشارکت](#مشارکت-در-پروژه)

## روش کار

تلویزیون‌های اندرویدی هم مثل گوشی‌های اندرویدی از ADB پشتیبانی می‌کنند. کافی است در «گزینه‌های توسعه‌دهنده» دیباگ USB را روشن کنید و یک بار اتصال کامپیوتر را روی تلویزیون تأیید کنید.

| مرحله | چه اتفاقی می‌افتد |
|---:|---:|
| **پشتیبان‌گیری** | فهرست برنامه‌های نصب‌شده و تنظیمات ذخیره می‌شود. |
| **غیرفعال‌سازی** | سرویس‌های ردیابی و تبلیغات، ردیف‌های پیشنهادی و برنامه‌های اضافی سازنده با <code dir="ltr">pm disable-user</code> غیرفعال می‌شوند. اسکریپت بازگردانی همه را برمی‌گرداند. |
| **نصب** | یک لانچر سبک نصب و صفحه اصلی پیش‌فرض می‌شود. |

**بدون روت، بدون کابل، بدون حذف هیچ برنامه‌ای و با یک دستور برای برگشت.** فهرست برنامه‌ها برای هر مدل فرق می‌کند؛ برای همین دستورالعمل دستیار از او می‌خواهد اول تلویزیون را بررسی کند و بپرسد از کدام قابلیت‌ها استفاده می‌کنید، بعد سراغ غیرفعال کردن برود.

## شروع سریع

کامپیوتر و تلویزیون باید به یک شبکه وصل باشند. روی کامپیوتر به یک ترمینال، Python 3، یکی از نسخه‌های JDK بین <span dir="ltr">17–22</span> و Android SDK با پلتفرم 34 و build-tools سری 34 نیاز دارید. دستیار کدنویسی می‌تواند Claude Code، [Codex](https://github.com/openai/codex)، [Gemini CLI](https://github.com/google-gemini/gemini-cli) یا [Antigravity CLI](https://antigravity.google/product/antigravity-cli) باشد. اگر دستیار ندارید، همین مراحل را با [نصب دستی](#نصب-دستی) انجام دهید.

| کجا | چه کار کنید |
|---:|---:|
| **1. روی تلویزیون** | بروید به Settings، بعد Device Preferences و About. روی Build هفت بار OK بزنید، برگردید به Developer options و USB debugging را روشن کنید. اگر گزینه‌ای برای دیباگ شبکه یا ADB هم هست، آن را هم روشن کنید. تلویزیون را روشن نگه دارید. |
| **2. روی کامپیوتر** | مخزن را با <code dir="ltr">git clone https://github.com/Gathin23/cleanyourtv</code> کلون کنید، پوشه را در دستیار باز کنید، محتوای [PROMPT.md](PROMPT.md) را در آن بچسبانید و مدل تلویزیون را بگویید. |
| **3. حین کار** | درخواست دیباگ را روی تلویزیون تأیید کنید و انتخاب کنید کدام برنامه‌ها بمانند، کدام‌ها در ردیف اصلی باشند و به چه ترتیبی، و آیا دستیار صوتی، Chromecast و آپدیت فریمور بمانند یا نه. |

کلون کردن مخزن مهم است، چون دستیار به جای نوشتن اسکریپت‌های خودش از همین اسکریپت‌های آزموده استفاده می‌کند: <code dir="ltr">tools/disable.sh</code> و <code dir="ltr">launcher/build-and-install.sh</code>. این‌ها پشتیبان می‌گیرند، مطمئن می‌شوند صفحه اصلی از دست نرود و راه برگشت را ثبت می‌کنند. دستیار پشتیبان می‌گیرد، غیرفعال می‌کند، لانچر را می‌سازد و نصب می‌کند و هر مرحله را با اسکرین‌شات از خود تلویزیون چک می‌کند.

## نتیجه کار

یک صفحه اصلی به سبک Apple TV؛ بدون ردیف‌های اسپانسری، بدون پیشنهادهای تکراری سازنده و بدون ارسال آمار استفاده از صفحه اصلی.

| بخش | چه می‌بینید |
|---:|---:|
| **صفحه اصلی تیره** | یک ردیف از برنامه‌های محبوب با گوشه‌های گرد. |
| **بخش بالایی** | نام برنامه انتخاب‌شده با حروف درشت و هاله‌ای به رنگ آیکونش. |
| **شبکه برنامه‌ها** | بقیه برنامه‌ها با فشار دادن دکمه پایین ظاهر می‌شوند. |
| **قاب شیشه‌ای** | قاب بین کاشی‌ها جابه‌جا می‌شود؛ کاشی انتخاب‌شده کمی بالا می‌آید و نامش را نشان می‌دهد. |
| **سه دکمه شیشه مات** | ورودی‌ها (HDMI با نام‌هایی که در تلویزیون گذاشته‌اید، AV و پخش زنده)، شبکه و تنظیمات. |
| **خوشامد، ساعت و تاریخ** | ساعتی ظریف با فونت [Outfit](https://fonts.google.com/specimen/Outfit) و محافظ صفحه هماهنگ با آن. گزینه <code dir="ltr">show_stats</code> اگر در دسترس باشد، مصرف پردازنده، حافظه و فضای ذخیره‌سازی را نشان می‌دهد؛ فقط وقتی صفحه اصلی روی صفحه است به‌روز می‌شود. |
| **تم‌ها و کارت‌های افزونه** | رنگ، پس‌زمینه، برنامه‌های محبوب و تعداد ستون‌ها بدون ساخت دوباره عوض می‌شوند. برنامه‌ها هم می‌توانند کارتی پیشنهاد بدهند که بعد از تأیید شما نمایش داده می‌شود. |

| | |
|---:|---:|
| ![نام برنامه انتخاب‌شده و هاله به رنگ آیکون](docs/focus-2-up-netflix.png) | ![منوی ورودی‌ها با HDMI، AV و پخش زنده](docs/inputs-menu.jpg) |
| بخش بالایی و هاله رنگی | ورودی‌ها و وضعیت اتصال |
| ![شبکه برنامه‌ها با قاب شیشه‌ای](docs/focus-1-fancode.png) | ![ساعت ظریف متحرک روی هاله](docs/clock-screensaver.png) |
| قاب شیشه‌ای و نام کاشی | محافظ صفحه با ساعت متحرک |
| ![تم Aurora با تصویر پس‌زمینه و دکمه‌های هم‌رنگ](themes/aurora/screenshot.jpg) | ![شش ستون و شش برنامه محبوب](themes/six-columns/screenshot.jpg) |
| تم Aurora | همان صفحه اصلی با شش ستون |
| ![جابه‌جا کردن کاشی با نگه داشتن OK](docs/tile-move.jpg) | ![کتابخانه برنامه‌های نصب‌شده](docs/app-library.jpg) |
| جابه‌جا کردن کاشی با دکمه‌های جهت | برگرداندن میان‌بر به صفحه اصلی |

## سازگاری با تلویزیون

| سیستم | چه کار می‌کند |
|---:|---:|
| **Android TV و Google TV** | غیرفعال کردن برنامه‌ها و نصب صفحه اصلی جدید. |
| **Fire TV** | فقط غیرفعال کردن برنامه‌ها، چون Fire OS اجازه عوض کردن صفحه اصلی را نمی‌دهد. روی Fire TV Box مدل ۲۰۱۵ با Fire OS 5 حتی دستورهای <code dir="ltr">pm</code> هم مسدود است. |
| **بعضی مدل‌های TCL مخصوص بازار چین** | نصب لانچر جایگزین مسدود است؛ این موضوع در ابتدای فهرست همان مدل نوشته شده. |
| **Samsung (Tizen)، LG (webOS)، Roku، Vizio و Hisense VIDAA** | از ADB پشتیبانی نمی‌کنند. می‌توانید [ردیابی را با ریموت خاموش کنید](https://cleanyour.tv/not-android). [پروژه‌هایی برای webOS](SHOWCASE.md#other-platforms-fire-tv-and-lg-webos) و [گزارش یک آزمایش روی Samsung با Tizen](docs/devices/samsung-tizen.md) هم هست. |

فهرست‌ها را خود کاربران روی تلویزیون‌هایشان آزموده‌اند و برای هر مدل یک پوشه در [examples](examples/) هست؛ از TCL و Sony و Xiaomi گرفته تا Philips، Hisense و صدها مدل دیگر. مدل خودتان را در [cleanyour.tv/tvs](https://cleanyour.tv/tvs) یا [فهرست کامل](examples/README.md) جست‌وجو کنید. اگر نبود، دستیار می‌تواند برنامه‌های تلویزیون شما را بررسی کند و بعد می‌توانید [فهرستتان را به پروژه اضافه کنید](CONTRIBUTING.md).

## نصب دستی

| چه لازم است | برای چه |
|---:|---:|
| **Python 3** | برای اجرای ابزارها. اولین دستور پایین یک محیط مجازی Python می‌سازد و وابستگی‌ها را نصب می‌کند. |
| **<span dir="ltr">JDK 17–22</span> و Android SDK** | برای ساختن لانچر. یک JDK کامل که <code dir="ltr">jlink</code> داشته باشد، پلتفرم 34 و build-tools نسخه 34.0.0 یا جدیدتر از سری 34. Gradle 8.9 با JDK 23 به بالا کار نمی‌کند. در Linux اسکریپت SDK را در <code dir="ltr">~/Android/Sdk</code> و Java را در <code dir="ltr">PATH</code> پیدا می‌کند. |

در macOS ابزارها را این‌طور نصب کنید:

<div dir="ltr" align="left">

```bash
brew install openjdk@17 android-commandlinetools
sdkmanager "platforms;android-34" "build-tools;34.0.0"
```

</div>

ابزار <code dir="ltr">tools/tv.py</code> از طریق شبکه و پورت 5555 به ADB وصل می‌شود. اگر این پورت بسته است و تلویزیون «دیباگ بی‌سیم» با کد جفت‌سازی دارد، یک بار با <code dir="ltr">adb</code> جفت کنید و بعد با <code dir="ltr">adb tcpip 5555</code> پورت را باز کنید؛ معمولاً تا ری‌استارت بعدی باز می‌ماند. راه دیگر این است که پورت بسته بماند و <code dir="ltr">TV_ADB_BINARY</code> را روی مسیر <code dir="ltr">adb</code> و <code dir="ltr">TV_HOST</code> را روی آدرس و پورتی بگذارید که صفحه دیباگ بی‌سیم نشان می‌دهد. [اتصال رمزنگاری‌شده ADB](tools/native-adb.md) · [رفع مشکلات اتصال](docs/TROUBLESHOOTING.md#connecting)

<div dir="ltr" align="left">

```bash
python3 -m venv tools/venv && tools/venv/bin/pip install -r tools/requirements.txt
export TV_HOST=192.168.1.50                                   # your TV's IP address

tools/venv/bin/python -I tools/tv.py --probe                 # model, Android version, firmware
tools/venv/bin/python -I tools/tv.py 'pm list packages'      # one shell command on the TV
tools/disable.sh examples/xiaomi-mi-tv-4a/debloat.txt        # apply a debloat list
tools/restore.sh examples/xiaomi-mi-tv-4a/debloat.txt        # undo it, stock launcher back
tools/venv/bin/python -I tools/check.py examples/xiaomi-mi-tv-4a/debloat.txt   # what a firmware update undid
TV_HOST=192.168.1.50 launcher/build-and-install.sh           # build the launcher and make it Home
tools/theme.sh themes/aurora                                 # push a theme; --reset removes it
```

</div>

| ابزار | چه می‌کند |
|---:|---:|
| [<code dir="ltr">tools/tv.py</code>](tools/tv.py) | کلاینت ADB به زبان Python برای اجرای دستور، انتقال فایل، ری‌استارت و اسکرین‌شات. [اتصال جفت‌شده و رمزنگاری‌شده](tools/native-adb.md) را هم پشتیبانی می‌کند. |
| [<code dir="ltr">tools/docker-build.sh</code>](tools/docker-build.sh) | لانچر یا یک افزونه را داخل Docker می‌سازد؛ خروجی را با <code dir="ltr">SKIP_BUILD=1</code> نصب کنید. [راهنما](tools/docker-build.md) |
| [<code dir="ltr">tools/b64push.py</code>](tools/b64push.py) | فایل‌های بزرگ را تکه‌تکه با Base64 منتقل و سالم بودنشان را بررسی می‌کند. |
| [<code dir="ltr">tools/relay.py</code>](tools/relay.py) | یک پورت محلی را به پورت ADB تلویزیون وصل می‌کند و فقط روی همین کامپیوتر گوش می‌دهد. [راهنما](tools/relay.md) |
| [<code dir="ltr">tools/disable.sh</code>](tools/disable.sh)، [<code dir="ltr">restore.sh</code>](tools/restore.sh) | برنامه‌های یک فهرست را غیرفعال می‌کنند و بر اساس وضعیتی که قبل از تغییر ثبت شده، برمی‌گردانند. |
| [<code dir="ltr">tools/recovery.py</code>](tools/recovery.py) | سابقه بازگردانی را می‌نویسد و دستورهای برگشت را به ترتیب چاپ می‌کند. |
| [<code dir="ltr">tools/check.py</code>](tools/check.py) | نشان می‌دهد آپدیت فریمور کدام تغییرها را برگردانده؛ <code dir="ltr">--fix</code> دوباره اعمالشان می‌کند. |
| [<code dir="ltr">tools/adb-closed.py</code>](tools/adb-closed.py) | بررسی می‌کند پورت ADB بسته است یا نه: اگر اتصال رد شود 0، اگر پورت باز باشد 1 و اگر جوابی نیاید یا بررسی انجام نشود 2 برمی‌گرداند. |
| [<code dir="ltr">tools/philips-api.py</code>](tools/philips-api.py) | بررسی می‌کند JointSpace در تلویزیون‌های Philips هنوز برای Home Assistant در دسترس است یا نه؛ اول HTTPS روی پورت 1926 و بعد 1925 را امتحان می‌کند و فقط اطلاعاتی را می‌خواند که بدون جفت‌سازی در دسترس است. |
| [<code dir="ltr">tools/privacy.py</code>](tools/privacy.py) | نشانه‌های سرویس‌های صوتی، تشخیص محتوا و تله‌متری را نشان می‌دهد؛ <code dir="ltr">--write</code> فهرستی در قالب ابزارهای غیرفعال‌سازی و بازگردانی ذخیره می‌کند. |
| [<code dir="ltr">tools/theme.sh</code>](tools/theme.sh)، [<code dir="ltr">theme_restart.py</code>](tools/theme_restart.py) | یک تم از [themes](themes/) را روی تلویزیون می‌فرستند و صفحه اصلی را دوباره اجرا می‌کنند. |
| [<code dir="ltr">tools/manage.py</code>](tools/manage.py) | افزونه‌ها، تم‌ها و تنظیمات را با اسکرین‌شات نشان می‌دهد، بررسی می‌کند چه چیزی نصب است و اسکریپت نصب، آپدیت یا حذف هر کدام را اجرا می‌کند. |
| [<code dir="ltr">tools/bench.py</code>](tools/bench.py) | زمان پاسخ، حرکت فوکوس، لگ، زمان باز شدن و برگشت به صفحه اصلی و مصرف پردازنده و حافظه در حالت بیکار را اندازه می‌گیرد و در JSON ذخیره می‌کند. |
| [<code dir="ltr">tools/trace.py</code>](tools/trace.py)، [<code dir="ltr">trace_report.py</code>](tools/trace_report.py) | از باز شدن، برگشت به صفحه اصلی و جابه‌جایی، رد Perfetto ضبط می‌کنند و تقسیم زمان را مقایسه می‌کنند. [راهنما](tools/trace.md) |
| [<code dir="ltr">tools/flamechart.py</code>](tools/flamechart.py) | از ردهای Perfetto نمودار قبل و بعد می‌کشد، با یک مسیر برای هر ترد. [راهنما](tools/flamechart.md) |
| [<code dir="ltr">tools/screendiff.py</code>](tools/screendiff.py) | اسکرین‌شات‌ها را پیکسل به پیکسل مقایسه می‌کند، از بخش‌های ماسک‌شده می‌گذرد و نام شبکه را محو می‌کند. [راهنما](tools/screendiff.md) |
| [<code dir="ltr">tools/race_calendar.py</code>](tools/race_calendar.py) | تقویم مسابقات F1 فصل را از Jolpica API به یک تم اضافه می‌کند. |
| [<code dir="ltr">launcher/build-and-install.sh</code>](launcher/build-and-install.sh) | نسخه کم‌حجم لانچر را می‌سازد، نصب می‌کند، صفحه اصلی را عوض می‌کند و اگر کار پیش نرفت همه چیز را به حالت قبل برمی‌گرداند. |

فهرست‌ها را می‌توانید بیرون از مخزن هم نگه دارید. مسیرهای نسبی نسبت به پوشه‌ای که دستور را از آن اجرا می‌کنید حساب می‌شوند و مسیر کامل هم قبول است.

<details>
<summary>نصب در Windows با PowerShell</summary>

به Python 3، یکی از نسخه‌های JDK بین <span dir="ltr">17–22</span> و پلتفرم 34 با build-tools سری 34 از SDK Manager نیاز دارید. اسکریپت اگر <code dir="ltr">JAVA_HOME</code> به نسخه مناسبی اشاره کند از آن استفاده می‌کند، وگرنه JDK همراه Android Studio را امتحان می‌کند.

<div dir="ltr" align="left">

```powershell
python -m venv tools\venv; tools\venv\Scripts\python.exe -m pip install -r tools\requirements.txt
powershell -ExecutionPolicy Bypass -File launcher\build-and-install.ps1 -TvHost 192.168.1.50
powershell -ExecutionPolicy Bypass -File tools\disable.ps1 -TvHost 192.168.1.50 examples\xiaomi-mi-tv-4a\debloat.txt
powershell -ExecutionPolicy Bypass -File tools\restore.ps1 -TvHost 192.168.1.50 examples\xiaomi-mi-tv-4a\debloat.txt
powershell -ExecutionPolicy Bypass -File tools\theme.ps1 -TvHost 192.168.1.50 themes\aurora
```

</div>

در Google TV نام بسته صفحه اصلی اصلی را هم به دستور بازگردانی بدهید: <code dir="ltr">-Stock com.google.android.apps.tv.launcherx</code>.

</details>

<details>
<summary>اسکریپت‌ها چطور مراقب‌اند صفحه اصلی از دست نرود</summary>

اسکریپت نصب بررسی می‌کند چه برنامه‌ای به دکمه HOME جواب می‌دهد و فقط لانچر اصلی شناخته‌شده را غیرفعال می‌کند. فهرست <code dir="ltr">KNOWN_STOCK_LAUNCHERS</code> شامل <code dir="ltr">com.google.android.tvlauncher</code>، <code dir="ltr">com.google.android.apps.tv.launcherx</code>، <code dir="ltr">com.google.android.leanbacklauncher</code> و <code dir="ltr">com.mitv.tvhome</code> است. با <code dir="ltr">STOCK_LAUNCHER=&lt;package&gt;</code> یا <code dir="ltr">-StockLauncher</code> می‌توانید بسته را خودتان مشخص کنید؛ مقدار <code dir="ltr">none</code> آن را فعال نگه می‌دارد.

- اگر فهرست، صفحه اصلی فعلی را غیرفعال کند و جایگزین واقعی‌ای در کار نباشد، اسکریپت از آن رد می‌شود و بقیه فهرست را ادامه می‌دهد.
- راه‌انداز اولیه، تنظیمات، <code dir="ltr">FallbackHome</code> و برنامه‌های تست کارخانه صفحه اصلی جایگزین حساب نمی‌شوند.
- در Google TV تا وقتی setupwraith می‌تواند جای صفحه اصلی را بگیرد، اسکریپت صفحه اصلی فعلی را نگه می‌دارد؛ مثلاً وقتی اتصال Wi-Fi هنوز دست راه‌انداز اولیه است.

بعد از این‌که اسکریپت نصب، لانچر جدید را صفحه اصلی کرد، می‌توانید همان فهرست را دوباره اجرا کنید. <code dir="ltr">FORCE_HOME=1</code> (یا <code dir="ltr">$env:FORCE_HOME</code> در PowerShell) این محافظ را دور می‌زند.

</details>

## میکروفون و حریم خصوصی

داشتن مجوز <code dir="ltr">RECORD_AUDIO</code> به این معنی نیست که برنامه واقعاً صدا ضبط می‌کند. از آن طرف، سرویس‌های تشخیص خودکار محتوا (ACR) بدون مجوز صدا هم می‌توانند ببینند روی صفحه چه پخش می‌شود. ابزار [privacy.py](tools/privacy.py) هر چه تلویزیون درباره سرویس‌های صوتی، تشخیص محتوا و تله‌متری بروز می‌دهد گزارش می‌کند و با <code dir="ltr">--write</code> یک فهرست غیرفعال‌سازی هم می‌سازد. این ابزار نمی‌تواند هدف واقعی یک سرویس را تشخیص دهد. [راهنمای حریم خصوصی](docs/privacy.md)

<div dir="ltr" align="left">

```bash
TV_HOST=192.168.1.50 tools/venv/bin/python -I tools/privacy.py
```

</div>

## لانچر

لانچری سبک به زبان Java، فقط چند صد کیلوبایت، مناسب تلویزیون‌هایی با ۱ گیگابایت رم. نه بلور دارد، نه ویدیو، نه مجوز اینترنت و نه سرویس پس‌زمینه. تلویزیون باید Android 8.0 یا بالاتر (API 26) داشته باشد؛ طبق <code dir="ltr">minSdk</code> در [build.gradle](launcher/app/build.gradle). [گزینه‌ها برای مدل‌های قدیمی‌تر](docs/TROUBLESHOOTING.md)

| قابلیت | چطور کار می‌کند |
|---:|---:|
| **شخصی‌سازی** | ترتیب برنامه‌های محبوب، برنامه‌های مخفی، برنامه پخش زنده، ۴ تا ۷ کاشی در هر ردیف و کاهش انیمیشن‌ها. تنظیمات در [config.xml](launcher/app/src/main/res/values/config.xml) است. |
| **تنظیمات روی خود تلویزیون** | نگه داشتن OK روی دکمه تنظیمات، تنظیمات لانچر را باز می‌کند؛ با <code dir="ltr">launcher_settings_button</code> یک فشار کافی است. تنظیمات خود تلویزیون هم از همان صفحه و از کاشی برنامه در دسترس است. |
| **چندزبانه** | زبان از تنظیمات تلویزیون گرفته می‌شود و برای زبان‌های راست‌به‌چپ، چیدمان هم برعکس می‌شود. |
| **تم‌ها** | پس‌زمینه، تصویر و چیدمان از یک فایل <code dir="ltr">config.json</code> که از طریق شبکه فرستاده می‌شود. ده‌ها تم آماده در [themes](themes/) هست. |
| **کتابخانه برنامه‌ها** | همه برنامه‌های نصب‌شده را ببینید و میان‌برشان را به صفحه اصلی اضافه یا از آن حذف کنید. [راهنما](docs/app-library.md) |
| **منوی کاشی** | <code dir="ltr">tile_menu</code> به‌طور پیش‌فرض روشن است: با نگه داشتن OK می‌توانید کاشی را جابه‌جا کنید یا اطلاعات برنامه را ببینید و اگر کتابخانه برنامه‌ها روشن باشد، کاشی را از صفحه اصلی بردارید. اگر منو خاموش باشد، نگه داشتن OK اطلاعات برنامه را باز می‌کند. |
| **کارت‌های افزونه** | برنامه‌ها می‌توانند کاشی‌ای پیشنهاد بدهند که بعد از یک بار تأیید نمایش داده می‌شود. [مشخصات کارت‌ها](docs/modules.md) |
| **افزونه‌ها** | برنامه‌های جداگانه‌ای که از طریق کارت‌ها وصل می‌شوند. [فهرست افزونه‌ها](addons/) |
| **محافظ صفحه با ساعت** | ساعت روی صفحه جابه‌جا می‌شود تا تصویر روی پنل نماند. |
| **دکمه‌های ریموت** | دکمه‌های ورودی، YouTube و تنظیمات بعد از عوض شدن صفحه اصلی هم کار می‌کنند. |

[تم‌ها، تنظیمات و افزونه‌ها با اسکرین‌شات](https://cleanyour.tv/addons) · [راهنمای تنظیمات، زبان‌ها، ریموت، محافظ صفحه و ساخت](docs/launcher.md)

## بازگردانی تلویزیون

فهرستی را که اعمال کرده‌اید نگه دارید. با یک دستور همه چیز به حالت قبل برمی‌گردد:

<div dir="ltr" align="left">

```bash
TV_HOST=192.168.1.50 tools/restore.sh examples/<your tv>/debloat.txt                                    # Android TV
TV_HOST=192.168.1.50 tools/restore.sh examples/<your tv>/debloat.txt com.google.android.apps.tv.launcherx  # Google TV
```

</div>

اسکریپت پیش از غیرفعال‌سازی، وضعیت تلویزیون را در <code dir="ltr">~/.cleanyourtv/</code> ثبت می‌کند. بازگردانی به برنامه‌هایی که از قبل غیرفعال بودند دست نمی‌زند و صفحه اصلی را به همان برنامه‌ای برمی‌گرداند که قبلاً فعال بود. لانچر جدید نصب می‌ماند و می‌توانید از تنظیمات برنامه‌ها حذفش کنید. اگر به کامپیوتر دسترسی ندارید، برنامه‌ها را از تنظیمات خود تلویزیون هم می‌شود دوباره فعال کرد. [راهنمای بازگردانی](docs/restore.md)

## بعد از آپدیت فریمور

آپدیت ممکن است برنامه‌های غیرفعال را دوباره روشن کند، صفحه اصلی سازنده را برگرداند یا برنامه تازه‌ای اضافه کند. ADB را طبق [شروع سریع](#شروع-سریع) دوباره روشن کنید، تلویزیون را با فهرستی که اعمال کرده بودید مقایسه کنید و با <code dir="ltr">--fix</code> آن‌ها را دوباره غیرفعال کنید.

<div dir="ltr" align="left">

```bash
TV_HOST=192.168.1.50 tools/venv/bin/python -I tools/check.py examples/<your tv>/debloat.txt
```

</div>

در [راهنمای آپدیت فریمور](docs/firmware-updates.md) کدهای خروجی، بررسی هفتگی، جزئیات <code dir="ltr">--fix</code> و مدل‌هایی که صفحه اصلی سازنده را نگه می‌دارند یا آپدیت را غیرفعال می‌کنند آمده است.

## رفع مشکلات

- **در macOS خطای “No route to host” می‌گیرید، با این‌که پورت باز است.** در System Settings بروید به Privacy & Security و بعد Local Network، به Terminal، iTerm2 یا VS Code اجازه بدهید و دوباره بازش کنید. این مجوز مال برنامه‌ای است که دستور را اجرا می‌کند. [رفع مشکلات اتصال](docs/TROUBLESHOOTING.md#connecting)
- **لانچر اصلی را فقط بعد از نصب و اجرای لانچر جدید غیرفعال کنید.** وگرنه ممکن است تلویزیون یک برنامه تست کارخانه را باز کند. اسکریپت نصب این ترتیب را رعایت می‌کند.
- **در Google TV ممکن است راه‌انداز اولیه، <code dir="ltr">com.google.android.tungsten.setupwraith</code>، جای صفحه اصلی را بگیرد و مدام کرش کند.** قبل از غیرفعال کردنش <code dir="ltr">dumpsys wifi &#124; grep -o 'cname=[^ ]*'</code> را بررسی کنید؛ اگر شبکه Wi-Fi را همین برنامه ذخیره کرده، اول از تنظیمات دوباره به شبکه وصل شوید. ابزار غیرفعال‌سازی این را خودش چک می‌کند. روی Chromecast و Google TV Streamer گوگل، غیرفعال کردن آن پخش از گوشی را هم از کار می‌اندازد. اگر صفحه اصلی گیر کرده، لانچر اصلی را با <code dir="ltr">tools/tv.py 'pm enable --user 0 com.google.android.apps.tv.launcherx'</code> برگردانید.

[راهنمای کامل رفع مشکلات](docs/TROUBLESHOOTING.md)

## سوالات متداول

<details>
<summary>بدون کامپیوتر یا بدون دانش برنامه‌نویسی هم می‌شود؟</summary>

بله. این اپ‌ها از فهرست‌های همین پروژه استفاده می‌کنند و کار را از طریق Wi-Fi انجام می‌دهند: اول برنامه کار را نشان می‌دهند، بعد برنامه‌ها را غیرفعال می‌کنند و راه برگشت هم دارند.

| اپ | سیستم | سازنده |
|---:|---:|---:|
| [**CleanMyTV**](https://github.com/wingedpanther/cleanmytv) | Mac، Windows و Linux | [@wingedpanther](https://github.com/wingedpanther) |
| [Tellyscope](https://github.com/man15h/tellyscope) | گوشی اندرویدی | [@man15h](https://github.com/man15h) |
| [Clean Your TV app](https://github.com/udhaykumarbala/cleanyourtv-app) | گوشی اندرویدی | [@udhaykumarbala](https://github.com/udhaykumarbala) |
| [TidyTV](https://github.com/jolan94/tidytv) | گوشی اندرویدی، از Google Play | [@jolan94](https://github.com/jolan94) |

این‌ها پروژه‌های مستقل‌اند و هر کدام مجوز خودش را دارد؛ مشکلات را در مخزن همان اپ گزارش کنید. [اپ‌های جامعه کاربران](https://cleanyour.tv/app)

</details>

<details>
<summary>ممکن است تلویزیون خراب شود؟</summary>

تغییرها فقط برنامه‌ها را در پروفایل کاربر غیرفعال می‌کنند. غیرفعال کردن یک برنامه حیاتی می‌تواند مشکل درست کند؛ برای همین فهرست را در دسته‌های کوچک و با اسکریپت بازگردانی آماده اعمال کنید. برنامه‌ها را از تنظیمات برنامه‌ها هم می‌شود دوباره فعال کرد. اگر تلویزیون حتی تا آن‌جا هم بالا نیامد، معمولاً می‌توانید از منوی ریکاوری آن را به تنظیمات کارخانه برگردانید. [بیشتر بخوانید](docs/faq.md#is-this-safe-can-it-brick-the-tv)

</details>

<details>
<summary>آپدیت فریمور چه می‌شود؟</summary>

در بیشتر فهرست‌ها آپدیت فریمور فعال می‌ماند. اگر فهرستی آن را غیرفعال کند، آپدیت فقط بعد از فعال کردن دوباره می‌رسد. آپدیت ممکن است برنامه‌های غیرفعال را برگرداند. [بعد از آپدیت چه کنیم](#بعد-از-آپدیت-فریمور)

</details>

<details>
<summary>برنامه‌های استریم چه می‌شوند؟</summary>

مثل قبل از Google Play آپدیت می‌شوند. لانچر برنامه‌های نصب‌شده را با همان روش معمول اندروید نشان می‌دهد و اجرا می‌کند.

</details>

<details>
<summary>چطور ترتیب برنامه‌ها را عوض کنم؟</summary>

روی دکمه تنظیمات OK را نگه دارید و «مرتب کردن برنامه‌ها» را انتخاب کنید. با OK یک کاشی را بردارید، با دکمه‌های جهت جابه‌جایش کنید و با Back سر جایش بگذارید؛ یک Back دیگر کار را تمام می‌کند. از منوی کاشی هم می‌توانید مستقیم «جابه‌جا کردن» را بزنید. [راهنمای تنظیمات](docs/launcher.md#launcher-settings-and-the-default-home)

</details>

<details>
<summary>می‌شود برای کسی در خانه‌ای دیگر انجامش داد؟</summary>

بله؛ با یک اتصال خصوصی [Tailscale](https://tailscale.com) روی تلویزیون، یا با کامپیوتر یا Apple TV‌ای که در همان شبکه محلی است و راه را به تلویزیون باز می‌کند. هیچ‌وقت پورت ADB را روی روتر به اینترنت باز نکنید. [راهنمای اتصال از راه دور](docs/REMOTE.md)

</details>

<details>
<summary>دسترسی ADB امنیت را به خطر نمی‌اندازد؟</summary>

ADB شبکه‌ای روی پورت 5555 رمزنگاری نمی‌شود و در بعضی تلویزیون‌ها هر دستگاهی در شبکه محلی می‌تواند به شل دسترسی پیدا کند. کارتان که تمام شد، همه گزینه‌های دیباگ را در گزینه‌های توسعه‌دهنده خاموش کنید و مجوزهای دیباگ قبلی را لغو کنید. بعد تلویزیون را ری‌استارت کنید و از کامپیوتر با <code dir="ltr">python3 tools/adb-closed.py &lt;tv ip&gt;</code> مطمئن شوید پورت بسته است. لانچر بعد از خاموش کردن دیباگ هم کار می‌کند. [بیشتر بخوانید](docs/faq.md#isnt-adb-access-a-security-hole)

</details>

<details>
<summary>تبلیغات داخل برنامه‌ها را هم می‌شود بست؟</summary>

تا حدی. در Android 9 به بالا می‌توانید از DNS خصوصی، مثلاً [AdGuard DNS](https://adguard-dns.io)، استفاده کنید تا دامنه‌های تبلیغاتی و ردیابی در کل سیستم بسته شوند. در این حالت درخواست‌های DNS تلویزیون به آن سرویس می‌رسد و تبلیغات YouTube هم حذف نمی‌شود. [راه‌اندازی و برگرداندن](docs/faq.md#can-it-block-ads-inside-apps-too)

</details>

<details>
<summary>چه تنظیماتی را در خود تلویزیون بررسی کنم؟</summary>

شناسه تبلیغاتی، مجوزهای موقعیت مکانی، Usage & diagnostics، اسکن همیشه فعال و حالت «فقط برنامه‌ها» را بررسی کنید. بهتر است Usage & diagnostics را پیش از غیرفعال کردن برنامه‌ها عوض کنید، چون در بعضی مدل‌ها بعد از آن این صفحه دیگر پیدا نمی‌شود. [مسیر تنظیمات در هر سیستم](docs/faq.md#are-there-switches-in-the-tvs-own-settings-worth-flipping-too)

</details>

<details>
<summary>از AirPlay پشتیبانی می‌کند؟</summary>

پروژه سرور AirPlay ندارد. Chromecast داخلی برای گوشی‌های اندرویدی سر جایش می‌ماند. برای iPhone می‌توانید از [android-airplay-server](https://github.com/jqssun/android-airplay-server) استفاده کنید. [یک اسکریپت نصب پیشنهادی](https://github.com/Gathin23/cleanyourtv/pull/84)

</details>

<details>
<summary>فایل APK آماده هست؟</summary>

نه؛ پروژه کد منبع را می‌دهد تا خودتان بسازید. دستور ساخت در [نصب دستی](#نصب-دستی) هست، با همان JDK و SDK که آن‌جا آمده.

</details>

## ماجرای پروژه

سازنده پروژه عکس‌های قبل و بعد تلویزیون پدر و مادرش را، که با Claude Code و از طریق Wi-Fi تمیزش کرده بود، [در X منتشر کرد](https://x.com/gathint/status/2111379569030939102). پست میلیون‌ها بار دیده شد و طی چند روز صدها نفر برای مدل‌های مختلف تلویزیون فهرست فرستادند. مخزن تا مدتی tv-vibehack نام داشت و لینک‌های قدیمی هنوز کار می‌کنند. پروژه به صدر مخزن‌های پرطرفدار GitHub رسید و رسانه‌های زیادی در کشورهای مختلف درباره‌اش نوشتند. [docs/PRESS.md](docs/PRESS.md)

## مشارکت در پروژه

مفیدترین کمک، فهرستی است که روی مدل تلویزیون خودتان آزموده‌اید. بهتر کردن لانچر یا دستورالعمل دستیار هم خیلی کمک می‌کند. اگر بر پایه این پروژه لانچر، تم، ابزار یا نسخه‌ای برای پلتفرم دیگری ساخته‌اید، آن را به [SHOWCASE.md](SHOWCASE.md) اضافه کنید.

[راهنمای مشارکت و تست‌ها](CONTRIBUTING.md) · [دستورالعمل دستیارهای کدنویسی](AGENTS.md)

<a href="https://github.com/Gathin23/cleanyourtv/graphs/contributors"><img src="https://contrib.rocks/image?repo=Gathin23/cleanyourtv&columns=16&max=400" alt="مشارکت‌کنندگان پروژه"></a>

<details>
<summary>تاریخچه ستاره‌ها در GitHub</summary>

<a href="https://star-history.com/#Gathin23/cleanyourtv&Date"><img src="https://api.star-history.com/svg?repos=Gathin23/cleanyourtv&type=Date" alt="نمودار تاریخچه ستاره‌ها" width="640"></a>

</details>

## ارتباط با ما

| موضوع | کجا |
|---:|---:|
| سوال درباره تلویزیون | [GitHub Discussions](https://github.com/Gathin23/cleanyourtv/discussions) |
| رسانه و همکاری | [hello@itsgathin.com](mailto:hello@itsgathin.com) |
| مشکلات امنیتی | به‌صورت خصوصی از [زبانه Security](https://github.com/Gathin23/cleanyourtv/security) و طبق [SECURITY.md](SECURITY.md) گزارش کنید. |

## شرایط استفاده

- CleanYourTV یک پروژه متن‌باز و مستقل است و هیچ رابطه تجاری، حمایت مالی یا تأییدی از طرف سازندگان تلویزیون و پلتفرم‌ها ندارد. نام برندها و مدل‌ها فقط برای مشخص کردن تلویزیون‌های آزموده‌شده آمده و علامت تجاری صاحبانشان است.
- ابزارها فقط از امکاناتی استفاده می‌کنند که خود تلویزیون در اختیار صاحبش می‌گذارد: گزینه‌های توسعه‌دهنده، دیباگ ADB و غیرفعال کردن برنامه‌ها با <code dir="ltr">pm disable-user</code>. نه روت می‌کنند، نه فریمور فلش می‌کنند و نه قفل‌ها، DRM یا محافظت از کپی را دور می‌زنند. مخزن هیچ نرم‌افزار سازنده، فریمور یا فایل APK ندارد.
- برنامه‌ها فقط غیرفعال می‌شوند و با <code dir="ltr">tools/restore.sh</code> برمی‌گردند. استفاده روی تلویزیونی که مال خودتان است و با مسئولیت خودتان. تغییر نرم‌افزار تلویزیون ممکن است روی گارانتی یا پشتیبانی اثر بگذارد.
- محتوا و ابزارها همان‌طور که هستند و بدون هیچ ضمانتی، تحت مجوز MITNC-1.0 / MIT ارائه می‌شوند.

## مجوز

این پروژه تحت [مجوز MITNC-1.0 (مشارکت‌های جدید) / MIT (مشارکت‌های قبلی)](LICENSE) منتشر شده است. فونت Outfit تحت [SIL Open Font License](launcher/FONT-LICENSE-OFL.txt) منتشر شده است.

</div>
