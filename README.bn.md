<p align="center">
  <a href="https://cleanyour.tv"><img src="docs/banner.png" alt="CleanYourTV: বিজ্ঞাপন ছাড়া আপনার টিভি" width="800"></a>
</p>

<p align="center">
  <a href="README.md">English</a> · <a href="README.he.md" lang="he" dir="rtl">עברית</a> · <a href="README.zh-CN.md">简体中文</a> · <a href="README.zh-TW.md">正體中文</a> · <a href="README.vi.md">Tiếng Việt</a> · <a href="README.ja.md">日本語</a> · <a href="README.it.md">Italiano</a> · <a href="README.pt-BR.md">Português</a> · <a href="README.nl.md">Nederlands</a> · <a href="README.de.md">Deutsch</a> · <a href="README.uk.md">Українська</a> · <a href="README.tr.md">Türkçe</a> · <a href="README.uz.md">Oʻzbekcha</a> · <a href="README.fr.md">Français</a> · <a href="README.es.md">Español</a> · <a href="README.el.md">Ελληνικά</a> · <a href="README.th.md">ภาษาไทย</a> · বাংলা · <a href="README.hu.md">Magyar</a> · <a href="README.fa.md" lang="fa" dir="rtl">فارسی</a>
</p>

<p align="center">
  <a href="https://cleanyour.tv">প্রকল্পের ওয়েবসাইট</a> ·
  <a href="PROMPT.md">অ্যাসিস্ট্যান্টের প্রম্পট</a> ·
  <a href="examples/README.md">টিভির তালিকা</a> ·
  <a href="SHOWCASE.md">কমিউনিটির প্রকল্প</a>
</p>

# CleanYourTV: বাংলা নির্দেশিকা

বাড়ির Wi-Fi দিয়ে Android TV বা Google TV-তে যুক্ত হয়ে নির্মাতার আগে থেকে ইনস্টল করা অ্যাপ, বিজ্ঞাপন আর তথ্য
সংগ্রহের সার্ভিস বন্ধ করুন, তারপর বিজ্ঞাপনে ভরা হোম স্ক্রিনের জায়গায় একটি পরিষ্কার লঞ্চার বসান। রুট লাগে না,
ফার্মওয়্যার ফ্ল্যাশ করতে হয় না, কেবল লাগে না। সিস্টেম অ্যাপগুলো শুধু **বন্ধ (disable)** করা হয়, আনইনস্টল করা হয়
না, আর এক লাইনের কমান্ডে সব আগের মতো ফিরিয়ে আনা যায়।

এই পাতাটি মূল বিষয়গুলো সংক্ষেপে বলে। প্রতিটি মডেল, অঞ্চল আর ফার্মওয়্যারের নিজস্ব অ্যাপ ও সীমাবদ্ধতা আছে, তাই
আগে নিজের টিভির সাথে মিলিয়ে নিন। কিছু বদলালে [ইংরেজি README](README.md)-ই মূল সংস্করণ; প্রতিটি মডেলের নোট আছে
[টিভির তালিকায়](examples/README.md)।

**Samsung, LG, Roku, Vizio বা Hisense VIDAA টিভি?** সেখানে CleanYourTV চলে না, তবে রিমোট দিয়েই ট্র্যাকিং বন্ধ করা
যায়: [cleanyour.tv/not-android](https://cleanyour.tv/not-android)

**অফিসিয়াল লিংক:** শুধু [cleanyour.tv](https://cleanyour.tv) আর এই রিপো। একই নামের অন্য ডোমেইন (যেমন
cleanyourtv.com বা clean-your-tv.net) এই প্রকল্পের নয়, আর CleanYourTV কোনো অ্যাপ স্টোরে কোনো অ্যাপ প্রকাশ করে না।

## কীভাবে কাজ করে

Android TV-তে ফোনের মতোই ডিবাগ ব্রিজ (ADB) থাকে। টিভির Developer options-এ USB debugging চালু করুন, একবার
কম্পিউটারকে অনুমতি দিন, তারপর তিনটি ধাপ:

| ধাপ | কী হয় |
|---|---|
| **ব্যাকআপ** | ইনস্টল করা প্যাকেজের তালিকা আর সেটিংস সংরক্ষণ। |
| **বন্ধ করা** | নির্মাতার টেলিমেট্রি, বিজ্ঞাপন সার্ভিস, কনটেন্টের সারি আর অপ্রয়োজনীয় অ্যাপ, `pm disable-user` দিয়ে। কিছুই আনইনস্টল হয় না, তাই রিস্টোর স্ক্রিপ্ট প্রতিটি ধাপ ফিরিয়ে দিতে পারে। |
| **ইনস্টল** | একটি ছোট নেটিভ লঞ্চার, যা ডিফল্ট হোম স্ক্রিন হয়। |

প্রতিটি ব্র্যান্ডে আলাদা অপ্রয়োজনীয় অ্যাপ থাকে, তাই [প্রম্পট](PROMPT.md) আপনার কোডিং অ্যাসিস্ট্যান্টকে দিয়ে আসল
টিভিতে সেগুলো খুঁজে বের করায়, আর আপনি ব্যবহার করতে পারেন এমন কিছুতে হাত দেওয়ার আগে আপনাকে জিজ্ঞেস করে।

## দ্রুত শুরু

| আপনার কাছে আছে | যা করবেন |
|---|---|
| **একটি কম্পিউটার** | কোডিং অ্যাসিস্ট্যান্টের সাথে প্রম্পট ব্যবহার করুন: নিচের তিনটি ধাপ। |
| **কম্পিউটার আছে, অ্যাসিস্ট্যান্ট নেই** | একই কাজ নিজে করুন: কমান্ডগুলো [নিজে হাতে করা](#নিজে-হাতে-করা) অংশে। |
| **শুধু ফোন বা ল্যাপটপ, কোডিং অ্যাসিস্ট্যান্ট নেই** | একটি [কমিউনিটি অ্যাপ](https://cleanyour.tv/app) বেছে নিন: স্বাধীন ডেভেলপারদের তৈরি, বিনামূল্যের ওপেন-সোর্স অ্যাপ। |

কম্পিউটারটি টিভির একই Wi-Fi-তে থাকতে হবে, তাতে একটি শেল, Python 3, JDK 17 থেকে 22-এর মধ্যে কোনোটি, আর
Android SDK platform 34 ও build-tools 34 লাগবে (অ্যাসিস্ট্যান্ট সেখানেই লঞ্চার বিল্ড করে)।

যেকোনোটি চলবে: Claude Code, [Codex](https://github.com/openai/codex),
[Gemini CLI](https://github.com/google-gemini/gemini-cli),
[Antigravity CLI](https://antigravity.google/product/antigravity-cli) বা
[DeepSeek Harness](https://github.com/deepseek-ai/deepseek-harness)।

| কোথায় | কী করবেন |
|---|---|
| **1. টিভিতে** | Settings → Device Preferences → About → **Build**-এ সাতবার OK চাপুন → পেছনে যান → Developer options → **USB debugging** চালু করুন। Network বা ADB debugging সুইচ থাকলে সেটাও চালু করুন। কিছু Sony সেটে পথটি Settings → System → About → **Android TV OS build**, আর Developer options-এ শুধু **ADB debugging** থাকে: সেটা চালু করুন। টিভি চালু রাখুন। |
| **2. কম্পিউটারে** | রিপোটি ক্লোন করে সেই ফোল্ডার অ্যাসিস্ট্যান্টে খুলুন (`git clone https://github.com/Gathin23/cleanyourtv`), তারপর [`PROMPT.md`](PROMPT.md) পেস্ট করে আপনার টিভির মডেল লিখুন। |
| **3. সাথে থাকুন** | টিভিতে "Allow USB debugging?" মেনে নিন, তারপর চেকলিস্টের উত্তর দিন: কোন অ্যাপ ব্যবহার করেন, ডকে কয়টি অ্যাপ আর কোন ক্রমে, ভয়েস অ্যাসিস্ট্যান্ট, Chromecast আর আপডেট রাখবেন কি না। |

ক্লোন করা জরুরি: অ্যাসিস্ট্যান্ট নিজে নতুন কিছু না লিখে এই রিপোর `tools/disable.sh` আর
`launcher/build-and-install.sh` ব্যবহার করে, আর ব্যাকআপ, হোম-সুরক্ষা ও রিস্টোরের রেকর্ড সেখানেই থাকে।

অ্যাসিস্ট্যান্ট ব্যাকআপ নেয়, অপ্রয়োজনীয় অ্যাপ বন্ধ করে, লঞ্চার বিল্ড ও ইনস্টল করে, আর টিভি থেকে স্ক্রিনশট নিয়ে
প্রতিটি ধাপ যাচাই করে। এই রিপো সাথে থাকলে প্রায় পনেরো মিনিট লাগে।

## কী পাবেন

Apple TV-র মতো দেখতে একটি হোম স্ক্রিন, যা পথ আটকায় না:

- **কালো হোম স্ক্রিন**: নিচে গোল কোণের ব্যান্ডে আপনার প্রিয় চারটি অ্যাপের ডক।
- **ওপরের তাক**: যে অ্যাপে ফোকাস আছে তার নাম বড় অক্ষরে, অ্যাপের ছবি থেকে নেওয়া রঙের আভাসসহ।
- **বাকি অ্যাপের গ্রিড**: Down চাপলে ওপরে উঠে আসে।
- **কাচের মতো একটি হাইলাইট**: এক টাইল থেকে আরেক টাইলে লাফিয়ে যায়; ফোকাস করা টাইল একটু ওঠে আর নাম দেখায়।
- **তিনটি বোতাম**: Inputs (টিভির সেটিংসে আপনার দেওয়া নামে HDMI পোর্ট, AV, Live TV), নেটওয়ার্কের নামসহ Wi-Fi বা
  Ethernet, আর Settings।
- **শুভেচ্ছা, ঘড়ি আর তারিখ**, আর মিলিয়ে একটি Clock স্ক্রিনসেভার।
- **থিম আর মডিউল কার্ড**: থিম রিবিল্ড ছাড়াই রঙ, ওয়ালপেপার, ডক আর কলাম বদলায়; অন্য অ্যাপ নিজের টাইল যোগ করতে
  পারে, তবে শুধু আপনার অনুমতিতে।

আর একটি টিভি যা আর আপনার বিরুদ্ধে কাজ করে না: স্পনসর করা সারি নেই, "Discover"-এর তাগাদা নেই, পেছনে অ্যানালিটিক্স
পাঠানো নেই, না চাওয়া অ্যাপ নেই।

![ফোকাস করা অ্যাপের নাম আর তার রঙের আভাস](docs/focus-2-up-netflix.png)

## কোন টিভিতে চলে

**Android TV** বা **Google TV** চলে এমন যেকোনো টিভিতে। লঞ্চারের জন্য টিভিতে **Android 8.0 (API 26) বা নতুন** লাগবে।

| প্ল্যাটফর্ম | কী চলে |
|---|---|
| **Android TV, Google TV** | অ্যাপ বন্ধ করা আর লঞ্চার, দুটোই। |
| **Fire TV** | শুধু অ্যাপ বন্ধ করার অংশ, কারণ Fire OS অন্য লঞ্চারকে হোম হতে দেয় না। |
| **চীনের বাজারের কিছু TCL সেট** | কোনো লঞ্চারই ইনস্টল করতে দেয় না; তাদের তালিকার শুরুতে তা লেখা আছে। |
| **Samsung (Tizen), LG (webOS), Roku, Vizio, Hisense VIDAA** | চলে না (ADB নেই)। বদলে ট্র্যাকিং বন্ধ করুন: [cleanyour.tv/not-android](https://cleanyour.tv/not-android)। |

**আপনার টিভি খুঁজুন:** [cleanyour.tv/tvs](https://cleanyour.tv/tvs)-এ সার্চ করুন, বা
[examples/README.md](examples/README.md)-এর পুরো তালিকা দেখুন। শুধু ব্র্যান্ড দেখে মিলে যাবে ধরে নেবেন না:
মডেল, অঞ্চল আর ফার্মওয়্যার মিলিয়ে নিন, অন্য মডেলের তালিকা নিজের টিভিতে চালাবেন না।

আপনার টিভি তালিকায় নেই? প্রম্পট নিজেই অপ্রয়োজনীয় অ্যাপ খুঁজে নেয়। পরে আপনার তালিকা যোগ করলে আপনার মডেলের পরের
জনকে এই ধাপটা আর করতে হবে না: [CONTRIBUTING.md](CONTRIBUTING.md)।

## নিজে হাতে করা

অ্যাসিস্ট্যান্ট যা করে, সবই আপনি নিজে চালাতে পারেন। নিচের কমান্ডগুলো রিপোর মূল ফোল্ডার থেকে চালান।
`192.168.1.50` শুধু উদাহরণ; আপনার টিভির IP দিন।

`tools/tv.py` পোর্ট 5555-এ নেটওয়ার্ক ADB ব্যবহার করে। যদি সেই পোর্ট বন্ধ থাকে আর টিভি পেয়ারিং কোডসহ Wireless
debugging দেয় (Chromecast with Google TV আর Google TV Streamer যেমন দেয়), তাহলে একবার সাধারণ `adb` দিয়ে পেয়ার
করুন, তারপর হয় `adb tcpip 5555` চালান, যা সাধারণত টিভি রিবুট হওয়া পর্যন্তই থাকে, নয়তো পোর্ট বন্ধ রেখে
[tools/native-adb.md](tools/native-adb.md)-এর পথ ধরুন। পেয়ারিংয়ের ধাপ আছে
[Troubleshooting](docs/TROUBLESHOOTING.md#connecting)-এ।

```bash
python3 -m venv tools/venv && tools/venv/bin/pip install -r tools/requirements.txt
export TV_HOST=192.168.1.50                                   # আপনার টিভির IP

tools/venv/bin/python -I tools/tv.py --probe                 # মডেল, Android সংস্করণ, ফার্মওয়্যার
tools/venv/bin/python -I tools/tv.py 'pm list packages'      # টিভিতে একটি শেল কমান্ড
tools/disable.sh examples/xiaomi-mi-tv-4a/debloat.txt        # একটি তালিকা প্রয়োগ
tools/restore.sh examples/xiaomi-mi-tv-4a/debloat.txt        # ফিরিয়ে আনা, আগের লঞ্চারসহ
launcher/build-and-install.sh                                # লঞ্চার বিল্ড করে হোম বানানো
tools/theme.sh themes/aurora                                 # একটি থিম পাঠানো; --reset সরিয়ে দেয়
```

**Xiaomi-র পথটি শুধু উদাহরণ।** আপনার টিভির সাথে মেলে এমন তালিকা ব্যবহার করুন।

স্ক্রিপ্টগুলো টিভিকে কখনো হোম অ্যাপ ছাড়া রাখে না: শুধু চেনা স্টক লঞ্চার বন্ধ করে, আর অন্য কোনো লঞ্চার HOME-এর
উত্তর না দেওয়া পর্যন্ত তালিকার হোম অ্যাপটি বাদ রাখে।

<details>
<summary><b>Windows (PowerShell)</b></summary>

প্রতিটি স্ক্রিপ্টের পাশে একটি PowerShell সংস্করণ আছে। Python 3 আর JDK 17 থেকে 22-এর মধ্যে একটি ইনস্টল করুন, আর SDK
Manager-এ platform 34 ও build-tools 34 যোগ করুন:

```powershell
python -m venv tools\venv; tools\venv\Scripts\python.exe -m pip install -r tools\requirements.txt
powershell -ExecutionPolicy Bypass -File launcher\build-and-install.ps1 -TvHost 192.168.1.50
powershell -ExecutionPolicy Bypass -File tools\disable.ps1 -TvHost 192.168.1.50 examples\xiaomi-mi-tv-4a\debloat.txt
powershell -ExecutionPolicy Bypass -File tools\restore.ps1 -TvHost 192.168.1.50 examples\xiaomi-mi-tv-4a\debloat.txt
```

</details>

সব টুলের তালিকা আর বিবরণ আছে [ইংরেজি README-র Tools টেবিলে](README.md#doing-it-by-hand)।

## লঞ্চার

Android TV-র জন্য একটি ছোট নেটিভ হোম স্ক্রিন: সাধারণ Java, 1 GB RAM-এর টিভির জন্য তৈরি। ব্লার নেই, ভিডিও নেই,
নেটওয়ার্কের অনুমতি নেই, ব্যাকগ্রাউন্ড সার্ভিস নেই।

| কী | কীভাবে |
|---|---|
| **কনফিগার** | ডকের ক্রম, লুকানো অ্যাপ, Live TV অ্যাপ, প্রতি সারিতে 4 থেকে 7 টাইল, কম অ্যানিমেশন। সব [`config.xml`](launcher/app/src/main/res/values/config.xml)-এ। |
| **টিভিতে সেটিংস** | লঞ্চারের সেটিংসের জন্য Settings-এ OK চেপে ধরে রাখুন। |
| **থিম** | Wi-Fi দিয়ে পাঠানো `config.json` থেকে ব্যাকগ্রাউন্ড, ওয়ালপেপার আর লেআউট, রিবিল্ড ছাড়া। [`themes/`](themes/) দেখুন। |
| **ভাষা** | টিভির ভাষা অনুসরণ করে, বাংলাসহ। Android 13 থেকে শুধু লঞ্চারের ভাষা আলাদা করে দেওয়া যায়: `tools/venv/bin/python -I tools/tv.py 'cmd locale set-app-locales com.gathin.tvhome --locales bn'`। |
| **টাইল মেনু** | টাইলে OK চেপে ধরলে ডকে যোগ, সরানো (Move) আর অ্যাপের তথ্য। |
| **মডিউল কার্ড** | যেকোনো টিভি অ্যাপ নিজের টাইল দিতে পারে; প্রতিটি একবার আপনি অনুমোদন করেন। [`docs/modules.md`](docs/modules.md) দেখুন। |
| **Clock স্ক্রিনসেভার** | আভার ওপর ভেসে বেড়ানো ঘড়ি, যাতে স্ক্রিনে দাগ না বসে। |
| **রিমোটের বোতাম** | স্টক লঞ্চার চলে যাওয়ার পরও Input, YouTube আর গিয়ার বোতাম কাজ করে। |

থিম, সুইচ আর অ্যাড-অন একসাথে, স্ক্রিনশটসহ: [cleanyour.tv/addons](https://cleanyour.tv/addons)। আরও বিস্তারিত:
[docs/launcher.md](docs/launcher.md)।

**অ্যাপ সাজানো:** Settings-এ (ওপরে ডানে) OK চেপে ধরে **Reorder apps** বেছে নিন। OK দিয়ে অ্যাপ তুলুন, তীরচিহ্ন দিয়ে
সরান, Back দিয়ে বসান, আবার Back দিয়ে শেষ করুন।

## টিভি আগের মতো ফিরিয়ে আনা

যে তালিকা প্রয়োগ করেছেন সেটা রেখে দিন। এক লাইনেই টিভি আগের অবস্থায় ফেরে:

```bash
TV_HOST=192.168.1.50 tools/restore.sh examples/<your tv>/debloat.txt                                    # Android TV
TV_HOST=192.168.1.50 tools/restore.sh examples/<your tv>/debloat.txt com.google.android.apps.tv.launcherx  # Google TV
```

| কী | কীভাবে |
|---|---|
| **আগে একটি রেকর্ড** | কিছু বদলানোর আগে `tools/disable.sh` টিভির অবস্থা লিখে রাখে, কম্পিউটারের `~/.cleanyourtv/`-এ। |
| **রিস্টোর সেটাই ফিরিয়ে দেয়** | যে প্যাকেজ আপনি আগে থেকেই বন্ধ করেছিলেন সেটা বন্ধই থাকে, আর হোম আগের মালিকের কাছে ফেরে। |
| **লঞ্চার থেকে যায়** | সরাতে চাইলে টিভির Settings → Apps থেকে সরান। |
| **কম্পিউটার নেই?** | টিভির নিজের Settings → Apps পাতা থেকেও প্যাকেজ আবার চালু করা যায়। |

আরও: [docs/restore.md](docs/restore.md)।

## ফার্মওয়্যার আপডেটের পরে

আপডেট পরিষ্কার করা সিস্টেমের ওপর বসে: তালিকার প্যাকেজ ফিরে আসে, হোম স্টক লঞ্চারে চলে যায়, আর নতুন অ্যাপ আসতে
পারে। [দ্রুত শুরু](#দ্রুত-শুরু)-র 1 নম্বর ধাপের মতো আবার ADB চালু করুন, তারপর টিভিকে আপনার তালিকার সাথে মিলিয়ে
দেখুন; `--fix` আবার ঠিক করে দেয়:

```bash
TV_HOST=192.168.1.50 tools/venv/bin/python -I tools/check.py examples/<your tv>/debloat.txt
```

আরও: [docs/firmware-updates.md](docs/firmware-updates.md)।

## কিছু ভুল হলে

পুরো তালিকা (ইংরেজিতে) আছে [docs/TROUBLESHOOTING.md](docs/TROUBLESHOOTING.md)-এ। সবচেয়ে জরুরি তিনটি:

- **macOS পোর্ট খোলা থাকলেও "No route to host" দেখায়**: System Settings → Privacy & Security → Local Network-এ
  Terminal, iTerm2 বা VS Code-কে অনুমতি দিন, তারপর অ্যাপটি বন্ধ করে আবার খুলুন।
- **নতুন লঞ্চার ইনস্টল হয়ে চালু হওয়ার পরেই স্টক লঞ্চার বন্ধ করুন**, নইলে হোম কোনো ফ্যাক্টরি টেস্ট অ্যাপে চলে যেতে
  পারে। ইনস্টল স্ক্রিপ্ট এই ক্রম নিজেই মেনে চলে।
- **Google TV-তে সেটআপ উইজার্ড** (`com.google.android.tungsten.setupwraith`) স্টক লঞ্চার বন্ধের পর হোম দখল করে
  সিস্টেমকে বারবার ক্র্যাশ করাতে পারে। তবে বন্ধ করার আগে `dumpsys wifi | grep -o 'cname=[^ ]*'` দেখুন: সেটআপের সময়
  সংরক্ষিত Wi-Fi নেটওয়ার্ক এর মালিকানায় থাকলে এটা বন্ধ করলে নেটওয়ার্কটি মুছে যায়। আগে Settings-এ নেটওয়ার্কটি ভুলে
  গিয়ে আবার যুক্ত হন (`tools/disable.sh` ততক্ষণ setupwraith বাদ রাখে)। আটকে গেলে:
  `tools/tv.py 'pm enable --user 0 com.google.android.apps.tv.launcherx'`।

## সাধারণ প্রশ্ন

<details>
<summary><b>আমি কোড জানি না, ল্যাপটপও নেই। তবুও কি করা যাবে?</b></summary>

হ্যাঁ। স্বাধীন ডেভেলপাররা CleanYourTV-র তালিকার ওপর ভিত্তি করে বিনামূল্যের, ওপেন-সোর্স অ্যাপ বানিয়েছেন, যা কোডিং
অ্যাসিস্ট্যান্ট ছাড়াই Wi-Fi দিয়ে কাজটা করে। এগুলো CleanYourTV-র সাথে যুক্ত নয়;
[cleanyour.tv/app](https://cleanyour.tv/app) দেখুন।

</details>

<details>
<summary><b>এটা কি নিরাপদ? টিভি কি নষ্ট হতে পারে?</b></summary>

কিছুই ফ্ল্যাশ, রুট বা মুছে ফেলা হয় না; প্যাকেজ শুধু ইউজার প্রোফাইলে বন্ধ করা হয়। ঝুঁকি হলো টিভি নির্ভর করে এমন কিছু
বন্ধ করে ফেলা, তাই তালিকা ছোট ছোট ধাপে প্রয়োগ করা হয় আর রিস্টোর স্ক্রিপ্ট তৈরি থাকে। টিভির নিজের Settings → Apps
পাতা থেকেও প্যাকেজ আবার চালু করা যায়।

আরও: [docs/faq.md](docs/faq.md#is-this-safe-can-it-brick-the-tv)

</details>

<details>
<summary><b>অ্যাপগুলো কি নষ্ট হবে না?</b></summary>

স্ট্রিমিং অ্যাপ Play Store দিয়েই আপডেট হয়, যেটায় হাত দেওয়া হয় না। লঞ্চার শুধু ইনস্টল করা অ্যাপের তালিকা দেখায় আর
সেগুলো খোলে।

</details>

<details>
<summary><b>ADB খোলা রাখা কি নিরাপত্তার ঝুঁকি নয়?</b></summary>

টিভিতে একবার "এই কম্পিউটারকে অনুমতি দিন" চাপতে হয়, Android অ্যাপ ডেভেলপ করার মতোই। কিন্তু নেটওয়ার্ক ADB পোর্ট
5555-এ এনক্রিপশন ছাড়া চলে, আর কিছু ফার্মওয়্যারে LAN-এর যেকোনো ডিভাইস শেল পেয়ে যায়, তাই কাজ শেষে বন্ধ করুন:

1. টিভিতে: Developer options → **USB debugging**, **Network/ADB debugging** আর **Wireless debugging**, যেগুলো আছে
   সব বন্ধ করুন, আর USB debugging-এর অনুমতিগুলো বাতিল (revoke) করুন।
2. টিভি রিবুট করুন, তারপর কম্পিউটার থেকে নিশ্চিত হন পোর্ট বন্ধ:
   `python3 tools/adb-closed.py <tv ip>`-কে অবশ্যই বলতে হবে যে পোর্ট বন্ধ (closed)।

ডিবাগিং ছাড়াও লঞ্চার কাজ করে। আরও, Wireless debugging-এর আলাদা পোর্ট যাচাইসহ:
[docs/faq.md](docs/faq.md#isnt-adb-access-a-security-hole)

</details>

<details>
<summary><b>অন্য বাড়ির কারো টিভিতে কি করা যায়?</b></summary>

হ্যাঁ, একই Wi-Fi-র বদলে একটি প্রাইভেট [Tailscale](https://tailscale.com) সংযোগ দিয়ে। কখনোই তাদের রাউটারে ADB পোর্ট
খুলে দেবেন না। ধাপে ধাপে: [docs/REMOTE.md](docs/REMOTE.md)।

</details>

<details>
<summary><b>শুধু APK ডাউনলোড করা যায় না?</b></summary>

না, কোনো আগে থেকে বানানো বাইনারি নেই। [নিজে হাতে করা](#নিজে-হাতে-করা) অংশের এক লাইনের স্ক্রিপ্ট দিয়ে বিল্ড করুন;
এক মিনিট লাগে, আর টিভিতে কী যাচ্ছে তা আপনার নিয়ন্ত্রণে থাকে।

</details>

## অবদান রাখুন

সবচেয়ে কাজের অবদান হলো আপনার টিভির debloat তালিকা, যাতে একই মডেলের পরের জনকে আবার খুঁজতে না হয়। ফরম্যাট আর
পরীক্ষার নিয়ম আছে [CONTRIBUTING.md](CONTRIBUTING.md)-এ; কোডিং এজেন্ট দিয়ে অবদান রাখলে
[AGENTS.md](AGENTS.md) দেখুন। লঞ্চারের উন্নতি, থিম, ডকুমেন্টেশন আর অনুবাদও স্বাগত। প্রতিটি PR-এ একটি বিষয়, আর কোন
টিভিতে পরীক্ষা করেছেন তা লিখুন। নিজের রিপোতে বানানো প্রকল্প [SHOWCASE.md](SHOWCASE.md)-এ যোগ করুন।

ইংরেজি README বদলালে এই পাতাটিও হালনাগাদ করলে খুব ভালো হয়।

## যোগাযোগ

| কীসের জন্য | কোথায় |
|---|---|
| **আপনার টিভি নিয়ে প্রশ্ন** | [GitHub Discussions](https://github.com/Gathin23/cleanyourtv/discussions) |
| **প্রেস ও অন্যান্য** | [ইংরেজি README-র যোগাযোগ অংশ](README.md#contact) |
| **নিরাপত্তা সমস্যা** | গোপনে জানান [Security ট্যাব](https://github.com/Gathin23/cleanyourtv/security) দিয়ে, দেখুন [`SECURITY.md`](SECURITY.md) |

## আইনি তথ্য

CleanYourTV একটি স্বাধীন ওপেন-সোর্স প্রকল্প, কোনো টিভি নির্মাতা বা প্ল্যাটফর্মের সাথে যুক্ত নয়। এটি শুধু টিভির নিজের
দেওয়া সেটিংস ব্যবহার করে (Developer options, ADB debugging আর Android-এর `pm disable-user`), রুট করে না, ফার্মওয়্যার
ফ্ল্যাশ করে না, কোনো লক, DRM বা কপি সুরক্ষা এড়ায় না। আপনার নিজের টিভিতে, নিজের দায়িত্বে চালান। পুরো লেখা:
[ইংরেজি README-র Legal অংশ](README.md#legal)।

## লাইসেন্স

[MITNC-1.0 (নতুন অবদান) / MIT (আগের অবদান) লাইসেন্স](LICENSE)। Outfit ফন্ট [SIL Open Font License](launcher/FONT-LICENSE-OFL.txt)-এর অধীনে।
