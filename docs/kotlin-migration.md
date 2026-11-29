# Переход backend Pet Care на Kotlin

Backend использует Java, JDK 25, Spring Boot 4.0.9 и Maven Wrapper. Миграция
сохраняет контракт `/api/v1` и схему PostgreSQL. Основные исходники находятся
в `services/backend/src/main/java`, интеграционные тесты — в
`services/backend/src/test/java`.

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
валидирует схему. Проверка JAR, PostgreSQL и клиентских сценариев входит
в итоговую приёмку [#78](https://github.com/lsdoggy/pet-care-v2/issues/78).

## Контракты для сохранения

| Область | Проверяемое поведение | Тесты |
| --- | --- | --- |
| PATCH | Частичное редактирование сохраняет пропущенные поля. В покупках явный `null` сохраняет название. У питомца пол сбрасывается значением `UNKNOWN`, а у ветприёма текстовая причина очищается пробельной строкой. | `CareTaskFlowTest`, `FoodShoppingFlowTest`, `PetFlowTest`, `VetFlowTest` |
| Изоляция владельцев | Чужие питомцы, задачи, ветеринарные записи и товары возвращают `404` в проверяемых операциях. Чужую покупку нельзя изменить или выполнить с пополнением. | `PetFlowTest`, `CareTaskFlowTest`, `VetFlowTest`, `FoodShoppingFlowTest` |
| Завершение задачи | Первый вызов для задачи с повтором возвращает новую задачу `PENDING`. Повторный вызов возвращает исходную `DONE` без создания ещё одной задачи. Для кормления повторный вызов сохраняет остаток. | `CareTaskFlowTest`, `FoodShoppingFlowTest` |
| Покупка с пополнением | Успешная операция меняет состояние покупки и остаток связанного товара. Повтор сохраняет `purchasedAt` и остаток. Попытка пополнить запас из несвязанной покупки возвращает `400`, покупка остаётся открытой. | `FoodShoppingFlowTest` |
