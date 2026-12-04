# Targeted dedicated/client audit

Temporary diagnostic source only; never install into a working world or ship in the release JAR.

Compile/reobfuscate in an isolated copy using Java17/Forge47.4.28. Package only harvesttrade/auditprobe/*.class with a separate mods.toml (modId harvesttrade_audit_probe, version1) and pack.mcmeta15. Do not copy release entry points/MixinConfigs.

Both distributions need -Dhtaudit.root=<isolated-audit-directory>. Server gameDir is <root>/server and the copied QA world is <root>/server/HTQAMigration. Client may use <root>/client-c. Start with the26-file profile excluding Numismatics, plus unchanged HarvestTrade0.2.13.1 and the diagnostic JAR.

Server fixture expects the completed network QA baseline: official scales at0,81,0; market stock97; exactly two stored player files, each with980coins and1Farmer's Delight cutting board. Never adapt these expectations by editing a working world. It verifies startup and persisted files, then calls the actual Create recipe execution handler. This is not a powered Crafter machine test. Runtime API returns null on no result.

Client fixture stops only after a real TitleScreen without overlay and verifies the loaded mod version/absence of Numismatics. Inspect client-audit.json/server-audit.json and process completion; exit code alone is not PASS. Onboarding must be disabled in the isolated client's options. Detailed evidence and limits: docs/SEC_AUDIT_2026-12-04.md.
