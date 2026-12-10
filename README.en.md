![Harvest & Trade](docs/images/banner.png)

# Harvest & Trade

A farming, cooking and village economy mod for Minecraft Java 1.20.1, Forge 47.4.28 and Java 17. Test branch version: **0.2.16-alpha**; previous checkpoint: 0.2.15-alpha. The long-term functional target is0.9.0-beta; it is not the current release. Tested with Create 6.0.8.

[Russian documentation](README.md) · [Developer handoff](PROJECT_HANDOFF.md) · [Roadmap](ROADMAP.md) · [Testing](docs/TESTING.md)

Two villager professions are implemented: crop buyer and Culinarian (unchanged chef_mentor ID). Features include village markets, supplies, four manual cooking pilots, normal/careful cooking, server-verified food quality and chef progression, and five personal encyclopedias with 442 entries. The Culinarian buys four verified manual-food pilots through single-use server quotes, shared village stock/budget and explicit partial-batch confirmation. [Runtime checks](docs/CULINARIAN_0.2.16.md). Regional food loot is implemented for nine vanilla structure families, preserving original rewards and using signed WORLD_LOOT that cannot be sold. Technical trade reuses external professions; reputation, D20 and contracts remain planned.

Knowledge is learned by eating or supported manual experimentation; simply receiving an item does not teach it. Buying recipes is no longer the progression model. Existing books and saves are preserved.

Build with JDK 17: `./gradlew build` (Windows: `.\gradlew.bat build`). The output is in `build/libs`. `runClient` is a minimal development profile and does not automatically include the complete 27-JAR test pack. Third-party binaries and worlds are not distributed here; see the [manifest](docs/data/modpack-manifest.json) and [integration limits](docs/INTEGRATIONS.md).

No JAR for 0.2.13.1-alpha is published on [GitHub Releases](https://github.com/H18A189/-Harvest-Trade/releases). Build from source using the command above. The Git tag identifies the source version. The owner has not chosen a licence yet.

The project knowledge base is maintained in Russian. Report reproducible bugs in [Issues](https://github.com/H18A189/-Harvest-Trade/issues), excluding personal data, tokens, world saves and secret provenance keys.

Optional technical traders reuse Create: Better Villagers1.3.2 with Stoneholm1.5.5 and Cloth Config11.1.136+forge. Three existing professions use the HT supply menu and wallet; no new Engineer entity or economy is registered. Twenty two-client scenarios, restart and optional dedicated loading passed within the documented scope. See [the report](docs/TECHNICAL_TRADERS.md).
