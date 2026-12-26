---
paths:
  - "launcher/**"
  - "companion/**"
---

# Architecture of the Arabic home

- **Two apps, one key.** The launcher has no network access and calculates nothing. `companion/`
  (`com.gathin.tvhome.prayer`) calculates the times with adhan-java, fetches the weather and sounds the adhan. The
  launcher's `Prayer.ask` calls the companion's `DataProvider`, guarded by a signature permission, so both APKs must be
  signed with the same key. `Prayer.demo` marks sample values when there is no companion.
- **The home is a layer on upstream.** `res/layout-ar/` adds `HomePanel` (prayer cards, verse, Ramadan count) under the
  app grid; in `MainActivity` the code for it is behind `islamic != null`. Ids used only in `layout-ar` must be declared in
  `res/values/ids.xml`. This TV's app order, locale and Live TV input are in `res/values/config.xml`.
- **Egypt's summer time.** The TV's zone data (2022a) lacks it. `Zones` exists in both apps with the same rule: change
  them together.
