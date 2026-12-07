# Технические торговцы: адресный REUSE FIRST

7 декабря2026. Ветка `feature/technical-traders-20261207` от проверенного1d35b8d/0.2.14/PR#4. Цель проекта0.9.0-beta не означает, что текущий этап уже Beta. Один агент. Исходная0.2.14/миры сохранены, новая контрольная bundle-копия проверена. Main/Release не объединяются.

## Предварительная проверка файла

[Create: Better Villagers1.3.2](https://modrinth.com/mod/create-better-villagers/version/82P3Yf7d), официальный Modrinthversion82P3Yf7d, Forge/Minecraft1.20.1. SHA-512 официального файла проверен, SHA-256 `f02c3785908584a3589b0fc4a08a07fbf80e69cef8f509932f5d4359271dc21d`. `mods.toml` требует Create `[6.0.4,6.1.0)` и Underground Village `>=1.5.2`; наш Create6.0.8 входит в диапазон. Лицензия ARR — бинарник и извлечённые авторские ресурсы в Git не включаются.

Выбранные обязательные зависимости: [Stoneholm1.5.5](https://modrinth.com/mod/underground-village-stoneholm/version/I07aEBPp), modId `underground_village`, требует ClothConfig>=11.1.136; [ClothConfig11.1.136+forge](https://modrinth.com/mod/cloth-config/version/t8TXrZvZ). Оба файла Forge1.20.1 с проверенными официальными SHA-512. Это новый генератор подземных поселений как реальная обязательная зависимость CBV, а не незаметное обновление исходных26модов. Пока устанавливаются только в отдельный тестовый профиль/новый мир. Runtime-совместимость оценивается отдельно от этого preflight.

В самом CBV JAR нет NBT-построек. Реальные зарегистрированные профессии: `create_better_villagers:andesite_worker`, `brassworker`, `copperworker`, `miner`. Поле TECHWRIGHT объявлено, но в этой версии не регистрируется — его не считать готовой профессией. Подключаются только первые три, miner остаётся в исходной системе. Workstation: соответственно `create:basin`, `create:rotation_speed_controller`, `create:steam_engine`; miner использует `create:mechanical_arm`.

Обычные механизмы фабрики становятся потенциальными POI — это свойство готового мода. HT не меняет чужую регистрацию, ограничивает свои покупки существующим официальным рынком поблизости. Сам POI может привлечь безработного жителя у фабрики; не заявлять устранённый конфликт и не создавать по такому блоку независимый рынок. Естественное появление мастерских в поверхностных vanilla-деревнях этим файлом не гарантируется.

## Адаптер и цены

`harvesttrade-trader-adapters.json`: RegistryID профессии, workstation, assortment, цены/партии и ограничения. Отсутствующий optional мод/предмет не создаёт ошибки загрузки; нет прямой compile/runtime зависимости HT на классы CBV. Совместное меню/кошелёк/36слотов/серверный token+sequence и rollback переиспользуются из Mentor. Привязка — только к уже зарегистрированным официальным весам деревни, в радиусе128 (конфиг16–256); новые рынки не создаются. Связь фиксируется на сеанс.

| Профессия | Товары и монеты |
|---|---|
| Andesite | `create:mechanical_harvester`25, `mechanical_plough`15, `millstone`50, `mechanical_bearing`40 |
| Brass | `create:windmill_bearing`80, `white_sail`4, `sail_frame`2, `super_glue`12 |
| Copper | `sliceanddice:slicer`100 |

Все цены взяты из GAME_DESIGN. Создание восьми покупных механизмов ограничивается адресно существующим фильтром P3, только при активном адаптере/доступном товаре. Mechanical bearing остаётся craftable. Create6.0.8 имеет один `white_sail`, а не16выдуманных RegistryID; базовый рецепт производит2, conversion frame↔sail1:1 проверяется отдельно. Ремонт/универсальные машины не ограничиваются глобально.

Vanilla emerald offers скрываются только для подключённых профессий. Старые предложения сохраняются в NBT для обратимости; другие профессии не затронуты. Пользовательские имена/RegistryID/NPC/исходные модели и AI сохраняются. Новая система репутации/контрактов/food-закупки не реализуется в этом адаптере.

## Проверки

Пока: статический preflight выполнен, сборка/реальные игровые проверки в работе. Не считать runtime PASS до фиксации результатов. Сохранённые1110loot/15P6 не повторяются, поскольку отдельный торговый этап не меняет их код. Регрессия Mentor/сырья и адресная сеть обязательны из-за общего Menu. Новые тестовые классы держать в tools/fixtures, отдельно от игрового JAR.

## Очередь после этапа

[Wares](https://modrinth.com/mod/wares) — особый следующий приоритет складов/опта/приёмки; [Pueblo Vivo](https://modrinth.com/mod/pueblo_vivo) — развитие поселений. Пока не подключены и не объявлены совместимыми.

Контракты: [Bountiful](https://modrinth.com/mod/bountiful), [Cozy Contracts](https://www.curseforge.com/minecraft/mc-mods/cozy-contracts). Репутация: [Observant Villagers](https://modrinth.com/mod/observant-villagers), [Reputated Villagers](https://modrinth.com/mod/reputated-villagers), [Village Diplomacy](https://modrinth.com/mod/village-diplomacy). Дополнительные профессии VillagersPlus/ReWorked/MoreVillagers — альтернативы, не одновременная установка. VillagersTradingPlus не нужен для уже имеющегося платёжного пути. Не создавать параллельную валюту, репутацию или рынок.
