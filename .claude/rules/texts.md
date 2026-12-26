---
paths:
  - "launcher/app/src/main/assets/**"
  - "launcher/app/src/**/{Verses,VersesTest,FitText,SaverText,HomePanel}.java"
  - "companion/app/src/main/res/raw/**"
  - "CREDITS.md"
  - "licenses/**"
---

# Texts and licences

- **Verses are data, never typed.** `Verses` reads `assets/texts.tsv`, imported unchanged from its sources with a
  SHA-256 for each text; `VersesTest` checks them. `FitText` resizes a text instead of cutting it.
- Licences of texts, fonts, photos and recordings are recorded in `CREDITS.md` and `licenses/`.
