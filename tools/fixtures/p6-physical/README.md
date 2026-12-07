# Физический dedicated P6 fixture

Только для **нового собственного тестового мира**, порт25595. Не запускать на рабочем профиле. Gameplay исходники не меняются. Fixture не входит в release JAR; тестовый HT и отдельный helper упаковываются раздельно.

1. JDK17, Forge47.4.28; задать JAVA_HOME/GRADLE_USER_HOME тестовой установки.
2. Собрать обычный `gradlew.bat build --offline --console=plain` и сохранить результат. Для локального известного Forge preflight допускается документированный флаг `'-Dnet.minecraftforge.gradle.check.certs=false'`.
3. Собрать диагностический выход `gradlew.bat jar --offline --console=plain -I tools/fixtures/p6-physical/fixture.init.gradle`. Этот init добавляет только fixture Java. Полученный JAR нельзя распространять как релизный.
4. `python tools/fixtures/p6-physical/prepare.py <repository> <existing-isolated-server> <NEW-destination> --jar <diagnostic-jar>` копирует26 сторонних JAR без Numismatics/helper и готовит конфигурацию/ресурсы. Подготовить `<destination>/server/libraries` из той же Forge установки (можно junction только к неизменяемым libraries). Старые миры не копируются.
5. После согласования окна запуска: `python tools/fixtures/p6-physical/run.py <destination> <jdk17-java.exe> --attempt <N>`.

Источник сторонних модов должен быть проверенным профилем26JAR. Prepare проверяет совпадение копий с источниками. Оригинальные JAR/миры не меняются. В новом конфиге только для теста lava объявлена restrictedFluids: это проверка точного известного fluid ID, не утверждение, что lava является блюдом.

Проверять статус **p6-physical-results.json**, содержимое cases, логи и остановку процесса. Exit0 недостаточен. Run архивирует предыдущее свидетельство, чтобы авария старта не выглядела новым результатом. Мировые ключи/миры/logs не коммитить.

Механическая энергия диагностически задаётся `setSpeed` +128/-128 RPM. Блок-сущности, RecipeManager, динамический генератор Slice & Dice, расход, тики мира, vanilla hopper transfer и выдача настоящие. Не строится электропривод/шестерённая сеть; `RecipeGridHandler` не вызывается инструментом. Полная цепь Crafter сама вызывает свой штатный recipe handler.

Crafter использует оригинальные ShapelessRecipe/Ingredient, полученные из сохранённого production source. Для отрицательного случая требуется зафиксированный механический цикл и опустошение каждой подающей воронки хотя бы раз; после неудачи ингредиенты могут вернуться в воронки. Выход ищется в сундуках, воронках, crafter NBT и выпавших предметах.

Mixer/Slicer имеют разрешённый положительный контроль на тех же блоках перед отрицательным. Chance0.001 проверяется структурной блокировкой всего рецепта, отсутствием расхода и выхода, а не неудачным случайным броском. Настоящий reload заново прогоняет теги/генерацию/фильтр; после него другая альтернатива того же тега снова должна дать готовый результат.

Central Kitchen проверяется оригинальной sequenced assembly (2 fried egg через vanilla hopper → настоящий DeployerFakePlayer → depot egg). После положительного контроля тот же Deployer пытается начать оригинальную chicken assembly с bread+cooked chicken. Нет искусственной выдачи результата. Никакой новый WORLD_LOOT или новая trade eligibility этим fixture не сертифицируются.

`run.py --supplement` выполняет только дополнительный четырёхблочный положительный Crafter-контроль, два FDpot-кейса и разрешённый fluid-output mixer-контроль. Штатный tag Farmer's Delight `heat_conductors` уже содержит vanilla hopper: campfire на2блока ниже котла действительно греет его через выходную воронку. Верхняя воронка подаёт исходные ингредиенты, боковая — миску, нижняя выгружает готовый суп в сундук. После разрешённого vegetable_soup тот же котёл получает beef/carrot/potato из верхней воронки, без ручных credit; за420тиков beef_stew не должен появиться/израсходовать ингредиенты. Кухня/NativeCredits напрямую не получают ручного автора. Последний mixer-кейс должен израсходовать gravel+100mBwater и создать ровно50mBwater при сохранённом запрете lava-рецепта.
