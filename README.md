# MTG Pack Sim (Android)

Open simulated Magic: The Gathering boosters with real card data and images from Scryfall.

- Pick any paper expansion, core, masters or draft-innovation set (searchable, filterable)
- Choose Play, Collector, Draft or Set Booster (tagged REAL PRODUCT when Wizards actually printed that pack for the set)
- Tap the sealed pack to tear it open, then flip cards one by one: foil shimmer, glow + haptic on rares, mythics and alt-arts
- Summary grid with per-card prices (Scryfall USD), pack value, session totals and top pull; tap any card for a large view / DFC flip / Scryfall link

## Build (GitHub Actions)
Push this folder to a GitHub repo. The `Build APK` workflow runs on every push; download the APK from the run's **Artifacts**.
A fixed debug keystore is included so new builds install over old ones.

Odds follow approximate published collation and are a simulation, not exact. Not affiliated with Wizards of the Coast or Scryfall.
