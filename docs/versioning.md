# Версии, диагностика и безопасный откат

Из корня репозитория:

```shell
git status
git log --oneline --decorate --graph --all
git tag --list
git diff v0.2.7-alpha..v0.2.8-alpha
git log --follow -- src/main/java/harvesttrade/cooking/Cooking.java
git show v0.2.7-alpha:src/main/java/harvesttrade/cooking/Cooking.java
```

Собрать старую версию отдельно, сохранив основное рабочее дерево:

```shell
git worktree add --detach ../HarvestTrade-0.2.7 v0.2.7-alpha
cd ../HarvestTrade-0.2.7
./gradlew build
```

На Windows команда сборки — `.\gradlew.bat build`, нужен JDK 17 и JAVA_HOME, указывающий на каталог JDK. Результат — build/libs. Первая сборка загружает зависимости; имеющийся кэш допускает --offline.

Если известно, что 0.2.7 работает, а 0.2.8 воспроизводит конкретную ошибку, используйте **отдельное** рабочее дерево:

```shell
git worktree add --detach ../HarvestTrade-bisect v0.2.8-alpha
cd ../HarvestTrade-bisect
git bisect start v0.2.8-alpha v0.2.7-alpha
# На каждом шаге собрать и проверить один воспроизводимый сценарий:
git bisect good
# либо git bisect bad; повторить до найденного коммита
git bisect reset
```

Другой вариант — отдельное клонирование и checkout старого тега. Если к тегу опубликован проверенный JAR, его можно скачать из вкладки Releases репозитория H18A189/-Harvest-Trade или командой `gh release download v0.2.7-alpha --pattern '*.jar' --dir ../release-0.2.7`. Проверяйте приложенный SHA-256. Теги опубликованных версий не перемещать, историю не переписывать, force push не использовать.

**Откат исходников или JAR не восстанавливает игровые миры.** Перед загрузкой мира другой версией отдельно сохраните каталог мира вместе с playerdata и мировым ключом происхождения. Не загружайте рабочий мир старой версией ради диагностики: используйте копию. Для исправления опубликованной ошибки создайте новую версию и коммит, не заменяйте старый релиз.

Обычный выпуск: git status → контрольная точка → небольшие коммиты → build/тесты → CHANGELOG/ROADMAP и ограничения → аудит staged → итоговый commit → tag → push main и tag → предварительный Release с соответствующим JAR/SHA-256 → проверка скачанного файла. Авторизация GitHub CLI проверяется отдельно от подключения ChatGPT. Пароли и токены не передаются в чат.

Публичная видимость H18A189/-Harvest-Trade согласована владельцем 3 декабря 2026 года. Наличие тега не гарантирует готовый Release-актив. Текущий процесс — [MAINTENANCE](MAINTENANCE.md).
