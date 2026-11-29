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

## Two editions
- **personal** (`com.mtgpacksim.app`, "Pack Sim"): your own build with the PackSim icon and the official card back.
- **store** (`com.packripper.app`, "Pack Ripper"): Google Play build with an original icon and no Wizards logos.

Play Store listing text, questionnaire answers and the 512px icon are in `store-listing/`. Privacy policy: `PRIVACY.md`.

The Play upload bundle builds only when the repo has the `UPLOAD_KEYSTORE_BASE64` and `UPLOAD_KEYSTORE_PASSWORD` secrets. The upload key is never committed.
