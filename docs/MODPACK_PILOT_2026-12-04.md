# Пилот модпака: baseline и малая оптимизация

4 декабря 2026. Экспериментальный состав, **не окончательное утверждение модпака**. Production-код, баланс, исходные JAR и рабочие миры не менялись. Повторный глобальный аудит кандидатов не проводился.

## Состав и контроль файлов

Платформа: Minecraft 1.20.1 / Forge 47.4.28 / Java 17 / Create 6.0.8 / стабильный HT 0.2.13.1-alpha. База — 26 сторонних JAR из `planned-core-no-numismatics.json`; Numismatics, сетевой QA helper и `HarvestTrade-current.jar` исключены. Вместо последнего взят исходный стабильный `harvesttrade-0.2.13.1-alpha.jar`, SHA-256 `ffa30c5dbd02a17e88a45a5d5371a3063923c6ea2b332ecc42e77876b644d37f`.

| Группа | Клиент | Dedicated |
|---|---|---|
| Baseline | 26 сторонних + HT + spark = 28 файлов | 28 файлов |
| Optimized | baseline + ModernFix + FerriteCore + Embeddium = 31 | baseline + ModernFix + FerriteCore = 30 |

spark установлен в обеих группах для равных условий измерения. Embeddium отсутствует на dedicated. Выбраны опубликованные официальные файлы из существующего аудита: ModernFix `5.28.9+mc1.20.1` (2026-11-28), FerriteCore `6.0.1` (2023-10-22), Embeddium `0.3.31+mc1.20.1` (2024-08-31), spark `1.10.53-forge` (2023-09-05). Официальные SHA-1/SHA-512 проверены при подготовке; локальные SHA-256, URL, обязательные и необязательные зависимости, стороны и все файлы профилей записаны в [manifest](data/modpack-pilot-manifest-20261204.json). Сторонние бинарники не публикуются.

## Подготовка и воспроизводимость

`tools/fixtures/modpack-pilot/prepare.py --root <локальный корень проекта>` создаёт отдельные клиентские и серверные профили в локальном `work/modpack-pilot-20261204`. Повторная подготовка заполненного профиля запрещена, чтобы случайно не подменить результаты. `prepare_client_launcher.py` адаптирует существующий локальный launcher; он не устанавливает диагностический игровой helper.

`run_dedicated.py --root <корень> --arm baseline|optimized` использует новые flat-миры с seed `20261204`, только loopback `25596`, view/simulation distance 2, Java `-Xms256M -Xmx2G`. Измеряет запуск до `Done`, RSS раз в секунду, heap через `jcmd GC.heap_info`, spark TPS/tick duration и `forge tps` после 90 секунд без игроков. Загрузка библиотек и миров в общий каталог не производится; Forge libraries доступны через отдельный junction.

Запуски требуют согласованного эксклюзивного окна без параллельной игры/компиляции. Один последовательный образец, прогретые файловые кэши и idle-мир не доказывают улучшение в выживании, на машинах Create или при нескольких игроках. Heap used без принудительного GC зависит от текущей фазы сборщика. FPS нельзя получить от dedicated.

## Сезонный preflight

Serene Seasons `9.1.0.3` требует GlitchCore `>=0.0.1.1`; эта зависимость отсутствует в baseline и отдельный сезонный runtime не запускался. Готовый `Croptopia X Serene Seasons 1.0.0` требует Croptopia `>=2.2.0`, тогда как исходный Croptopia JAR сообщает runtime-версию `0.0NONE`. Бинарники и их metadata не исправлялись.

Проверены девять фактических seasonal tags в готовом compat-файле и их существование в Serene Seasons. Все ссылки найдены: item IDs сверены с историческим runtime-export; block IDs — с именами blockstate assets Croptopia, что слабее свежего registry dump. Через `javap` подтверждены ключи `general.seasonal_crops`, `general.crop_tooltips`, `general.out_of_season_crop_behavior`, `general.underground_fertility_level` в `sereneseasons/fertility.toml`.

`season_preflight.py` подготовил локальный **неустановленный** datapack-эквивалент с `replace:false` и необязательными ссылками. Он не меняет чужой JAR и не включён в manifest; файлы готового compat-пака не публикуются. Это возможность обойти только неподходящую проверку версии data-only мода; рост/tooltip/теплица/сады и сезонные переходы ещё не проверены. [Очищенный отчёт](data/modpack-pilot-season-preflight-20261204.json) сохраняет факты и ограничения. Официальный конкретный GlitchCore-файл ещё не выбран; сборка с сезонами не объявляется готовой.

## Проверки

Статически: 26 исходных SHA-256 совпали; четыре официальных candidate hashes совпали; manifest не содержит Numismatics/helpers; Embeddium не попал на dedicated; Python fixtures компилируются; `git diff --check` выполнен. Production-сборка не требуется для этих изменений: игровой код не затронут, тестируется существующий стабильный JAR.

Результаты реальных запусков и непроверенные сценарии дополняются после эксклюзивного окна. Готовность совместного выживания, FPS, двухклиентский цикл, миграция старого мира и окончательный состав этим preflight не подтверждены.
