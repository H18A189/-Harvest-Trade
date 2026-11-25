Current local release: **0.2.13.1-alpha**. Five supplied art themes,442 unique entries including33 winemaking/brewing drinks,416 supplied descriptions per language. Existing progress/IDs and P6 remain intact. BnC recipes have a read-only fermentation/pouring adapter; fluid manual authorship and custom Winery recipe layouts are not claimed. GitHub publication requires CLI authorization. Build and isolated actual client/dedicated-server checks passed; fluid manual-authorship and custom Winery layouts remain incomplete.

![Harvest & Trade](docs/images/banner.png)

# Harvest & Trade

A cozy medieval farming, cooking and village economy mod. Grow crops, taste dishes, cook by hand and develop your chef skill.

[Русский](README.md) · [Roadmap](ROADMAP.md) · [Changelog](CHANGELOG.md) · [Architecture](docs/architecture.md) · [Version recovery](docs/versioning.md)

**Current local version:0.2.13-alpha. GitHub publication is pending authentication.** Four personal culinary encyclopedias show discovered dishes and actual supported recipe layouts.416 entries:332 Overworld,42 Ocean,18 Nether,24 End;413 have a supported display method. Safe one-time/partial book delivery and spare volumes for5 coins. Existing knowledge, economy and P6 remain intact. [Scope, evidence and limitations](docs/encyclopedias-0.2.13.md) · [Artist texture specification](docs/encyclopedia/texture-spec.md). The owner's final painted backgrounds are pending; functional themes are included.


## Requirements and installation

Minecraft Java **1.20.1**, Forge **47.4.28**, Java **17**. No additional mandatory mod is declared for the core. Pilot cooking requires Farmer’s Delight (tested **1.3.4** Forge). Optional P6 integrations: Create **6.0.8**, Slice & Dice **3.6.0**, Central Kitchen **1.5.1** for Create 6.0.8. Slice & Dice requires Kotlin for Forge ≥4.3.0 (available pack: **4.12.0**); Create bundles its required Flywheel/Ponder libraries. Third-party JARs are not redistributed.

Back up your world; install the release JAR into an isolated Forge profile's mods folder and replace the previous Harvest & Trade JAR. Never install a diagnostic test JAR into a working profile. No license has been selected on behalf of the owner.

## Implemented features

- Official village stalls, trading scales and a villager crop buyer; market data belongs to the settlement.
- Crop sales with dynamic prices/stock and a server wallet. Click sells one; Shift sells at most one actual stack.
- Kitchen supplies; recipe sales removed. Four pilot dishes are discovered by eating or manual experiments. Legacy knowledge and reference books are preserved.
- Manual ingredient placement, server recognition and shared book layouts; no dish selector or automatic filling.
- Quick cooking or a four-hit careful minigame; five quality grades, persistent chef XP and batches up to 64 according to skill.
- Server transactions and provenance checks. Public prepared-food trading remains **disabled**.

Open the kitchen with **Shift + empty-main-hand right click** on a crafting table/cutting board; stew requires a heated Farmer’s Delight pot. Normal block interaction is preserved.

## Automation

Farming, cutting, flour, dough, bread, intermediate products and ingredient fluids remain available. Explicit item categories and recipe-specific decisions control the pilots.

| Dish | Manual cooking | External production |
|---|---|---|
| Egg sandwich | Both modes | Allowed, server grade C policy, no chef XP/manual attestation |
| Mixed salad | Both modes | Detected recipe paths blocked |
| Chicken sandwich | Both modes, unknown experiments allowed | Detected recipe paths blocked |
| Beef stew | Both modes, heat required; unknown experiments allowed | Detected recipe paths blocked |

P3 supply restrictions remain. Used containers, bottles, buckets, furnaces, campfires and existing equipment loot are not globally disabled. Unknown dynamic serializers require review; this is not a complete food catalog or a guarantee for every possible modpack. [Test evidence](docs/p6.md).

## Gallery

The following images are historical 0.2.7 screenshots; the old recipe-sales tab has since been removed. Current pilot cooking evidence is in [the 0.2.11 report](docs/knowledge-pilot-0.2.11.md).

**Actual in-game 0.2.7-alpha screenshots.** The existing UI is preserved in 0.2.8.

![Mentor](docs/images/mentor-recipes.png)
![Cookbook](docs/images/cookbook-chicken.png)
![Manual kitchen](docs/images/cooking-ready.png)
![Crop buyer](docs/images/buyer.png)

[Supply tab](docs/images/mentor-supplies.png). [Tavern/order board](design/0.2.7-alpha/README.md) are design concepts only, not active features.

## Build, roadmap and reporting issues

JDK 17: `./gradlew build` or `.\gradlew.bat build` on Windows; the wrapper is included. The build does not depend on research JARs. `runClient` uses a separate run directory; keep working worlds out of it.

Report issues privately with exact versions, reproducible steps, expected/actual behavior and a relevant redacted log excerpt. Do not upload tokens, private paths, complete working worlds or provenance keys.

P7 food trading/D20/reputation, P8 catalog, P9 contracts, P10 new models/structures and P11 wider testing/balance remain planned. See [ROADMAP](ROADMAP.md). Dedicated-server, multiplayer latency and all GUI scales need further verification; no planned system is represented as released.
