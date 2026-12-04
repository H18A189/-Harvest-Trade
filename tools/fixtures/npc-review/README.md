# NPC и PackageItem — изолированный fixture

Собрать два Java в отдельной Forge mapped копии, reobfJar. В отдельный helper JAR только harvesttrade/npcreview/*.class + mods.toml modId=harvesttrade_npc_review и pack15. Основной release JAR не содержит fixture. Профиль26безNumismatics/HT0.2.13.1/Forge47.4.28/Java17. Свойство htqa.root — корень отдельного стенда, client-a — папка настоящего клиента.

Нужна **копия** мира завершающего Num-free теста: официальный рынок/весы0,81,0, stock17. Fixture убирает соседний mentorDesk и Villager в пределах20, выдаёт1000монет/2пшеницы, дважды создаёт безработного, первый NPC реально погибает. Клиент отправляет production Sell через реальные menuId/token. Нельзя запускать на рабочем мире. Первый этап ждёт естественного назначения профессии, не выдаёт её командой.

Дополнительно вызывается Create PackageItem API для проверки NBT/HMAC/split, а не физический многоблочный механизм. Диагностическая подпись еды создаётся на сервере напрямую; XP/мини-игра не тестируются этим кейсом. Приготовление пилотов уже имеет собственные тесты.

Результаты npc-review-results.json и create-package-results.json. При ошибке npc-review-failure.json, штатный stop после записи. Отсутствие exception/exit0 само по себе не PASS: проверять результирующий статус. См. [протокол](../../../docs/NPC_AND_PACKAGE_REVIEW_2026-12-04.md).
