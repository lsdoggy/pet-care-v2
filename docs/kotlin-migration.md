# Переход backend Pet Care на Kotlin

Backend использует Java и Kotlin, JDK 25, Spring Boot 4.0.9 и Maven Wrapper
3.10.0. Миграция сохраняет контракт `/api/v1` и схему PostgreSQL.
Исходники находятся в `services/backend/src/main/java` и
`services/backend/src/main/kotlin`, интеграционные тесты — в
`services/backend/src/test/java`. Сборка также поддерживает `src/test/kotlin`.

## Этапы

1. [#79](https://github.com/lsdoggy/pet-care-v2/issues/79) — исходное поведение зафиксировано тестами.
2. [#80](https://github.com/lsdoggy/pet-care-v2/issues/80) — смешанная сборка Maven и перенос `HealthController`.
3. [#82](https://github.com/lsdoggy/pet-care-v2/issues/82) — перенос модуля `device`.
4. [#83](https://github.com/lsdoggy/pet-care-v2/issues/83) — перенос предметных областей backend.
5. [#81](https://github.com/lsdoggy/pet-care-v2/issues/81) — завершение перехода и обновление документации.

## Проверка после каждого этапа

Linux и macOS, из корня репозитория:

```bash
cd services/backend
./mvnw -version
./mvnw -B clean test
```

Windows PowerShell, из корня репозитория:

```powershell
Set-Location services/backend
.\mvnw.cmd -version
.\mvnw.cmd -B clean test
```

Из корня репозитория также выполните `git diff --check`. Отчёты Maven Surefire
находятся в `services/backend/target/surefire-reports`.

## Исходный прогон

29 ноября 2026 года на Linux, JDK 25.0.5.0.3 и Maven 3.10.0, ревизия
`1de237b`. Команда `./mvnw -B clean test` до добавления проверок выполнила
76 тестов. Ошибок, падений и пропусков — 0.

После добавления регрессионных проверок та же команда выполнила 78 тестов.
Ошибок, падений и пропусков — 0.

`*FlowTest` используют Spring Boot, MockMvc и H2 в режиме совместимости
с PostgreSQL. Flyway применяет общие миграции и вариант для H2, Hibernate
валидирует схему. Полная проверка PostgreSQL и клиентских сценариев входит
в итоговую приёмку [#78](https://github.com/lsdoggy/pet-care-v2/issues/78).

## Смешанная сборка

В effective POM Spring Boot 4.0.9 управлял Kotlin 2.2.21. В проекте
зафиксирован Kotlin 2.3.21, поскольку поддержка JVM target 25 появилась
в ветке 2.3. Версия Maven-плагина, стандартной библиотеки, рефлексии
и плагина `kotlin-spring` согласована через `kotlin.version`.
См. [документацию Kotlin о поддержке Java 25](https://kotlinlang.org/docs/whatsnew23.html#kotlin-jvm-support-for-java-25).

В фазах `compile` и `test-compile` сначала работает компилятор Kotlin,
которому доступны исходники обоих языков. Затем `javac` компилирует Java
с доступом к скомпилированным классам Kotlin. Общая цель компиляции — JVM 25.
`HealthController` перенесён на Kotlin, существующий Java-тест проверяет
код `200`, тип `application/json` и ответ `{"status":"ok"}`.

Из `services/backend` на Linux или macOS выполните:

```bash
./mvnw -B help:effective-pom
./mvnw -B clean test
./mvnw -B package
java -jar target/backend-0.0.1-SNAPSHOT.jar
```

Для запуска JAR нужен PostgreSQL. Настройки подключения описаны в
[инструкции по локальному запуску](../SETUP-VSCODE.md#34-postgresql-docker).
После старта проверьте `curl --fail http://localhost:8080/api/v1/health`.

Локальный прогон на JDK 25.0.5.0.3 и Maven 3.10.0 выполнил 78 тестов
командой `./mvnw -B clean test`. Ошибок, падений и пропусков — 0.
`javap` подтвердил версию байткода 69 (Java 25) у Kotlin-контроллера
и Java-точки входа. Отдельная проверка во временной копии подтвердила,
что тестовые исходники Java и Kotlin могут ссылаться друг на друга.

`./mvnw -B package` повторно выполнил все 78 тестов и собрал исполняемый JAR.
JAR запустился на отдельном PostgreSQL 17.12. Flyway применил 22 миграции
до версии V23, `GET /api/v1/health` вернул `200 OK`,
`application/json` и `{"status":"ok"}`.

В GitHub Actions проверка `Tests / backend` выполнила
`./mvnw --batch-mode clean test` на Temurin 25. Прошли все 78 тестов.
Проверки web и mobile также прошли. [Прогон PR #84](https://github.com/lsdoggy/pet-care-v2/actions/runs/46300979983)

## Контракты для сохранения

| Область | Проверяемое поведение | Тесты |
| --- | --- | --- |
| PATCH | Частичное редактирование сохраняет пропущенные поля. В покупках явный `null` сохраняет название. У питомца пол сбрасывается значением `UNKNOWN`, а у ветприёма текстовая причина очищается пробельной строкой. | `CareTaskFlowTest`, `FoodShoppingFlowTest`, `PetFlowTest`, `VetFlowTest` |
| Изоляция владельцев | Чужие питомцы, задачи, ветеринарные записи и товары возвращают `404` в проверяемых операциях. Чужую покупку нельзя изменить или выполнить с пополнением. | `PetFlowTest`, `CareTaskFlowTest`, `VetFlowTest`, `FoodShoppingFlowTest` |
| Завершение задачи | Первый вызов для задачи с повтором возвращает новую задачу `PENDING`. Повторный вызов возвращает исходную `DONE` без создания ещё одной задачи. Для кормления повторный вызов сохраняет остаток. | `CareTaskFlowTest`, `FoodShoppingFlowTest` |
| Покупка с пополнением | Успешная операция меняет состояние покупки и остаток связанного товара. Повтор сохраняет `purchasedAt` и остаток. Попытка пополнить запас из несвязанной покупки возвращает `400`, покупка остаётся открытой. | `FoodShoppingFlowTest` |
