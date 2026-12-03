![Harvest & Trade](docs/images/banner.png)

# Harvest & Trade

A farming, cooking and village economy mod for Minecraft Java1.20.1, Forge47.4.28 and Java17. Current game version: **0.2.13.1-alpha**. Tested Create:6.0.8.

[Russian documentation](README.md) · [Developer handoff](PROJECT_HANDOFF.md) · [Roadmap](ROADMAP.md) · [Testing](docs/TESTING.md)

Two villager professions are implemented: crop buyer and chef mentor. Features include village markets, supplies, four manual cooking pilots, normal/careful cooking, server-verified food quality and chef progression, and five personal encyclopedias with442entries. Public prepared-food purchasing is **disabled**. The Engineer, regional food loot, reputation, D20 and contracts are planned.

Knowledge is learned by eating or supported manual experimentation; simply receiving an item does not teach it. Buying recipes is no longer the progression model. Existing books and saves are preserved.

Build with JDK17: `./gradlew build` (Windows: `.\gradlew.bat build`). The output is in build/libs. `runClient` is a minimal development profile and does not automatically include the complete27-JAR test pack. Third-party binaries and worlds are not distributed here; see the [manifest](docs/data/modpack-manifest.json) and [integration limits](docs/INTEGRATIONS.md).

[Releases](https://github.com/H18A189/-Harvest-Trade/releases) may provide verified binaries; a Git tag alone does not mean a downloadable release asset exists. The owner has not chosen a licence yet.

The project knowledge base is maintained in Russian. Report reproducible bugs in [Issues](https://github.com/H18A189/-Harvest-Trade/issues), excluding personal data, tokens, world saves and secret provenance keys.
