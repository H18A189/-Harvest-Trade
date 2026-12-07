# Интеграции и состав проверенного профиля

Платформа: Minecraft1.20.1 / Forge47.4.28 / Java17 / Create6.0.8. Сам мод объявляет обязательными только Minecraft/Forge. Для четырёх пилотных блюд и современной печки наставника нужен Farmer's Delight; без него сохранён старый Mentor Desk. Отсутствующие optional-товары скрываются. Точный минимальный профиль проверялся исторически, не вся матрица сочетаний.

[Manifest27 файлов](data/modpack-manifest.json) содержит SHA-256, реальные modIds/Forgeversions и объявленные зависимости из сохранённых данных. Он не содержит JAR или утверждения о праве их перераспространения. Имя файла и версия, показанная Forge, могут различаться: Croptopia4.0.1 сообщает 0.0NONE, Cultural0.16.7 сообщает 0.16.6, EpheroLib1.2.0 сообщает 0.1.2, TrailTales2.4-all сообщает 2.40. Это зафиксированные метаданные, не повод автоматически менять совместно загружавшийся файл.

> Собственная валюта согласована как дальнейшее направление ([DEC-034](DECISIONS.md)); это не изменение текущего профиля. У тестовых 27 JAR в сохранённом manifest не найдено объявленных зависимостей от `numismatics`; актуальные код, ресурсы и конфигурация сборки Harvest & Trade не содержат прямых ссылок на него. Сейчас используется `TestWalletCurrency`. Это статическая проверка, не подтверждение безопасного удаления из существующего мира. Клиент, dedicated, реальные зависимости, сохранения и рецепты ещё проверяются по CUR-001.

## Исходные 27 файлов

| Файл | Mod ID / загруженная версия |
|---|---|
| BrewinAndChewin-1.20.1-3.2.1.jar | brewinandchewin = 1.20.1-3.2.1 |
| crabbersdelight-1.20.1-1.2.3.jar | crabbersdelight = 1.2.3 |
| create-1.20.1-6.0.8.jar | create = 6.0.8 |
| CreateNumismatics-1.1.0+forge-mc1.20.1.jar | numismatics = 1.1.0+forge-mc1.20.1 |
| create_central_kitchen-1.20.1-for-create-6.0.8-1.5.1.jar | create_central_kitchen = 1.5.1 |
| create_ratatouille-1.20.1-1.3.8.jar | ratatouille = 1.3.8 |
| create_winery-2.0.3-forge-1.20.1.jar | create_winery = 2.0.3 |
| Croptopia-1.20.1-FORGE-4.0.1.jar | croptopia = 0.0NONE |
| culturaldelights-0.16.7.jar | culturaldelights = 0.16.6 |
| Delightful-1.20.1-3.8.1.jar | delightful = 3.8.1 |
| delightlib-26.05.18-1.20-forge.jar | delightlib = 26.05.18-1.20-forge |
| diegesis-forge-1.20.1-1.0.0-beta.14.jar | diegesis = 1.0.0-beta.14 |
| ends_delight-2.6.1+forge.1.20.1.jar | ends_delight = 2.6.1+forge.1.20.1 |
| EpheroLib-1.20.1-FORGE-1.2.0.jar | epherolib = 0.1.2 |
| FarmersDelight-1.20.1-1.3.4.jar | farmersdelight = 1.20.1-1.3.4 |
| farmers_croptopia-1.20.1-3.2.1.jar | farmers_croptopia = 3.2.1 |
| fruitsdelight-1.1.3.jar | fruitsdelight = 1.1.3 |
| kotlinforforge-4.12.0-all.jar |  (language provider / версия не в обычном поле) |
| miners_delight-1.20.1-1.4.5-backport.jar | miners_delight = 1.20.1-1.4.5-backport |
| moredelight-26.05.20-1.20-forge.jar | moredelight = 26.05.20-1.20-forge |
| MyNethersDelight-1.20.1-1.10.4-backport.1.jar | mynethersdelight = 1.20.1-1.10.4-backport.1 |
| oceansdelight-1.0.2-1.20.jar | oceansdelight = 1.0.2-1.20 |
| RamadanDelight-1.20.1-1.7.jar | ramadandelight = 1.7 |
| sliceanddice-forge-3.6.0.jar | sliceanddice = 3.6.0 |
| stackedblocks-25.02.13-1.20-forge.jar | stackedblocks = 25.02.13-1.20-forge |
| VeggiesDelight-1.20.1-1.9.3.jar | veggiesdelight = 1.9.3 |
| [1.3support]trailandtales_delight-2.4-all.jar | trailandtales_delight = 2.40 |

Таблица сформирована из существующего manifest без повторного экспорта реестра. Загруженные 36 пунктов Mods включали Minecraft/Forge/вложенные библиотеки; это не 36 отдельных скачанных сторонних JAR. KotlinforForge4.12.0 — languageprovider; Create содержит Ponder/Flywheel. Slice&Dice требует KotlinforForge≥4.3.0; CentralKitchen сохранён вариант для Create6.0.8. Дополнительные ограничения и versionRange каждого файла — в manifest, а не только в краткой таблице.

Ссылки, объявленные авторами в метаданных, не доказывают точный URL скачанного JAR. Лицензии/перераспространение всех файлов отдельно не проверены. Для будущего воспроизведения профиля нужен официальный точный download-source аудит, а не публикация бинарников в этом репозитории.

## Матрица оригинальных способов приготовления

| Способ | Рецепт / знания | Книга / автозаполнение | Качество/XP и предел |
|---|---|---|---|
| Верстак/инвентарь | Точные vanilla ShapedRecipe/ShapelessRecipe; ручной неизвестный разрешён | После изучения, массовая выдача неизвестных отфильтрована | Native не даёт ручные HT бонусы |
| FD котёл | Оригинальные 6 входов/тара/нагрев; автор по серверным ручным кредитам | Родной RecipeBookMenu после знания | Hopper/capability не создаёт авторство |
| FD доска | Оригинальный инструмент/случайные выходы, реальное взаимодействие | Нет собственной vanilla книги; не имитируется | Вероятностный исход не гарантируется как детерминированный |
| FD сковорода в руке | Реальное завершение использования над источником тепла | Нет отдельной книги | Проверена говядина, не все блюда/наследники |
| Установленная сковорода/печь/коптильня/костёр | Поведение не заменено; еда обучает | Изученные vanilla smelting/smoking поддержаны; не обещается каждая UI интеграция | Надёжный автор производства не установлен |
| BnCkeg | Read-only брожение+розлив по настоящим API; употребление обучает | Собственной персональной native книги HT нет | Нет жидкостного proof/XP; один реальный ускоренный keg тест |
| Create:Winery | Неизвестные нестандартные типы сохранены с исходными сведениями | requires_review | Не выдумывать время/условия |
| Аддоны точных FD классов | Базовый адаптер может применяться | Как у базового устройства | Проверен один Crabber рецепт, не каждый аддон |
| Create / Slice&Dice / CentralKitchen | P6 адресные ограничения; egg разрешён | Знание игрока не открывает машинный запрет | Нет ручного XP; eggC как политика по ID |
| JEI | В проверенном 27 профиле отсутствует | Адаптер скрытия не реализован | Не объявлять отсутствие утечки в будущем профиле |

Полный протокол [native-recipes](native-recipes-0.2.12.md) — историческая версия; сведения по брожению обновлены в [0.2.13.1](encyclopedia-art-0.2.13.1.md). Нельзя переносить read-only отображение в статус безопасного авторства.

## P3/P6 и обходы

P3 ограничивает создание новых мисок/покупного оборудования по проверенным сериализаторам, включая оба обнаруженных способа durianbowl из Fruits Delight. Возврат уже использованной тары и create:emptying сохраняется. Производство тары, её возврат и преобразование должны различаться; неизвестное помечается для разбора. Существующий конечный лут оборудования в структурах не запрещён.

P6 хранит исходный Recipe до внешнего фильтра. Внешний egg_sandwich разрешён C без XP/ручного proof; mixed_salad/chicken_sandwich/beef_stew защищены от проверенных машинных производных. Верстак/котёл после 0.2.12 допускают настоящий ручной контекст, не просто recipeID. Выращивание/нарезка/мука/тесто/хлеб/полуфабрикаты/жидкие ингредиенты не запрещаются глобально.

Изготовленные ранее предметы не удаляются. Configpreserve/disable — явное административное изменение политики, не игровая уязвимость. Полный обзор реальных машин и неподтверждённых путей — [p6](p6.md), [KNOWN_ISSUES](KNOWN_ISSUES.md).

## Согласованный будущий модпак — НЕ установлен этим заданием

Список из большого задания после 0.2.9 сохраняется, но существование совместимых Forge1.20.1 версий ещё не подтверждено. Статус каждой группы в ROADMAP MOD-001..011; установка отдельными группами с промежуточными запусками, client/servermanifest и SHA. Неподходящий Fabric/NeoForge файл не заменяет отсутствующий Forge.

| Группа | Кандидаты / правило |
|---|---|
| Ландшафт | Tectonic, Terralith, Incendium, Nullscape; проверить совместимость первых двух/настройки в новых мирах |
| Данжи | When Dungeons Arise, Seven Seas, Dungeons and Taverns, Explorify |
| YUNG’s | API, Better Dungeons, Mineshafts, Ocean Monuments, Desert Temples, Jungle Temples, Nether Fortresses, Strongholds, Witch Huts, End Island, Bridges, Extras, Better Caves, Cave Biomes; отсутствие подходящей версии — блокер |
| Оптимизация | Embeddium, ModernFix, FerriteCore, ImmediatelyFast, Entity Culling, Clumps, Chunky, spark; без OptiFine/Rubidium/тяжёлой прегенерации |
| Графический optional | Oculus+Complementary Reimagined только после проверки; основные тесты без шейдеров |
| Удобство | ShulkerBoxTooltip, Mouse Tweaks, Inventory Profiles Next, Crafting Tweaks, AppleSkin, Jade, Controlling, Enchantment Descriptions, Equipment Compare, Better Advancements; клавиши/сортировка в торговле |
| Атмосфера | AmbientSounds, Sound Physics Remastered, Falling Leaves, Particular Reforged, Not Enough Animations, Better Third Person, Legendary Tooltips; умеренная нагрузка/анимации/звук |
| Строительство/быт/транспорт 19 | Supplementaries, Handcrafted, Chipped, Create Copycats+, Macaw’s Roofs/Windows/Bridges, AstikorCarts Redux, Comforts, Lootr, Corpse, Chat Heads, Exposure, Polymorph, Storage Drawers, Storage Delight, Visual Workbench, BetterF3, Eating Animation |
| Фэнтези-кандидаты | Mowzie’s Mobs, The Graveyard, Legendary Monsters, L_Ender’s Cataclysm, Better Combat, Simply Swords, Iron’s Spells ’n Spellbooks, Epic Knights, Relics, Guard Villagers; список открыт пожеланиям друзей |
| Тропы | Pxl’s Paths / Simply Desire Paths: умеренное вытаптывание/зарастание и защита грядок/декора/Create через доступный конфиг |
| Голос | Simple Voice Chat:48 блоков/группы/приватные/голосили PTT/личнаягромкость; UDP24454 инструкция после определенияхостинга, сетьнеизменять безразрешения |
| Карта | Antique Atlas8.0.1 и Here Be Doodles; проверить реальное наличие/API меток, JourneyMap не добавлять |

SmallShips/CarryOn не добавлять; BorninChaos в резерве. BetterCombat/анимации/ножи, Corpse/смерть/дюпы, Polymorph/рецептные обходы, Lootr/персональный лут, YUNG’s/пещеры/Край, опасность для торговых жителей — отдельные проверки. Мощный ранний лут/постоянная осада фермы не соответствуют концепции.

В проверенном 27 профиле **не подтверждены** AntiqueAtlas, HereBeDoodles, SereneSeasons, Diet, HandsOnDelight, JEI, Lootr. Это не заявление об отсутствии файлов в других личных сборках пользователя. API атласа/голосовое соединение/сезонность не объявляются проверенными.


## REUSE FIRST: первичный отбор и плановый26профиль

[Аудит71кандидата и всех задач](MOD_REUSE_AUDIT.md) отделяет авторские заявления/конкретный файл/JAR/API от runtime.12новых JAR прочитаны адресно, новые gameplay-кандидаты не установлены. [Плановый26manifest без Numismatics](data/planned-core-no-numismatics.json) сохраняет исходные хеши, [исторический27manifest](data/modpack-manifest.json) не изменён. Два реальных клиента/сделки/restart26профиля проверены; полный список рецептов27/26 и старые Num-активы — нет. [Протокол](NUMFREE_NETWORK_2026-12-04.md).

Предпочтения: установленный Create/FD для логистики/компоста, один Serene либо Ecliptic для сезонов, один livestock эксперимент, один village/road генератор. Bountiful — первый динамический-contract кандидат, HT reward/demand адаптер ещё нужен. Pueblo Vivo и DDV изучены адресно, не заменяют registry/market автоматически. Точная стоимость/состав утверждаются после групповых тестов; общий большой список выше не означает уже установленную сборку.

## Адресный пилот04.12 после первичного аудита

[MODPACK_PILOT](MODPACK_PILOT_2026-12-04.md) содержит реальные client/dedicated проверки, точные manifest/hashes четырёх официальных файлов и осторожные измерения ModernFix/FerriteCore/Embeddium/spark. Embeddium экспериментален из-за Diegesis tainted-instance; Serene/GlitchCore не запускались, подготовлен только data-only сезонный preflight. Нет утверждения о готовом животноводстве/новых деревнях/атмосфере.26база остаётся следующим тестовым составом; исторические27JAR/миры не менялись.

## Технические торговцы: адресная проверка7декабря

Create: Better Villagers1.3.2 — текущий кандидат вместо собственной профессии Инженера. Обязательные зависимости конкретного файла: Stoneholm1.5.5 и ClothConfig11.1.136+forge; Create6.0.8 остаётся прежним. [Точные файлы/лицензии/SHA](data/technical-traders-mods.json), [runtime-протокол](TECHNICAL_TRADERS.md). JAR добавлены только в отдельный новый профиль; не в исходные26модов и не в Git. Основная HT-сборка не получает жёсткую зависимость на классы CBV.

Голосовой чат, дворфы/гоблины и отдельная расовая экономика больше не обязательны. Новые альтернативы контракта/репутации/поселений — очередь исследования, не утверждённые совместимые установки. Приоритет после этого этапа — Wares; не ставить альтернативы одновременно.
