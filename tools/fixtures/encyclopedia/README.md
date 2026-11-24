# Temporary real-game encyclopedia probes

These sources are outside the release source set. Never ship their classes or diagnostic JARs with a release.

Compile in a disposable copy of the project on Java17/Forge47.4.28. The main test uses the existing `tools/fixtures/native/NativeGameTest.java`; remove its @Mod and @Mod.EventBusSubscriber annotations in the temporary source copy, because EncyclopediaGameTest drives those native regression methods itself. Package only the matching test classes and a separate diagnostic mods.toml. Do not package a second HarvestTrade entry point or MixinConfigs from the fixture project.

- EncyclopediaGameTest: separate diagnostic mod ID harvesttrade_encyclopedia_test, client distribution. `encyclopedia-test-mode.txt` in isolated gameDir is primary, restart or spare. Tests delivery/GUI/discovery, then actual existing native regression and death; restart checks persisted state and EN/RU/variant navigation. Real rendered screenshots use Minecraft's Screenshot API.
- EncyclopediaServerProbe: separate mod ID harvesttrade_server_ency_probe, isolated dedicated server only. Two sequential test clients receive personalized book data; first player's knowledge is explicitly diagnostic setup. A test copy of that book replaces the second player's corresponding item; no production duplication mechanic is added. The server shuts down after both disconnect.
- EncyclopediaRemoteProbe: separate mod ID harvesttrade_remote_ency_probe, client distribution only. `remote-reader.txt` is a or b. It checks the actual server menu/personal page and exits normally.

Do not put these probes into working worlds. Test resets, supplied items and knowledge setup are intentional fixture operations, not release behavior. Keep logs/screenshots separate from successful build claims. Pair fixture completion markers with exit codes; a client exiting normally alone is not a passed scenario.

EncyclopediaAuditProbe is the targeted post-audit fixture (mod ID harvesttrade_ency_audit). It validates32 new prepared results against the actual registry/source recipes, cooks the new End/Ocean samples, exports only the416-entry encyclopedia catalog and captures final book pages. It requires encyclopedia-additions.json copied from docs/data/encyclopedia-audit.json in the isolated game working directory. No original delivery/death/network scenario is repeated by this fixture.
