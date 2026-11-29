# Переход backend Pet Care на Kotlin

Код приложения находится в `services/backend/src/main/kotlin`. Проект
использует Kotlin 2.3.21, JDK 25, Spring Boot 4.0.9 и Maven Wrapper 3.10.0.
Контракт `/api/v1` и схема PostgreSQL сохранены. Интеграционные тесты
находятся в `services/backend/src/test/java`. Сборка компилирует их после
Kotlin-тестов из `src/test/kotlin`, если те присутствуют.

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

## Модуль устройств

Контроллер, сервис, репозиторий, сущность, DTO и исключение для отсутствующего
устройства перенесены в `src/main/kotlin`. Сохраняются маршруты `/api/v1/devices`,
поля ответа, маскирование токена и перенос регистрации при смене владельца.
Регистрация по-прежнему использует отдельную транзакцию, блокировку найденной
строки и повтор после конфликта уникальности токена.

- Для входных полей, которые проверяет Jakarta Validation, используйте
  `@field:` и сверяйтесь с прежним контрактом отсутствующего или явного
  `null`. В `RegisterDeviceRequest` эти свойства допускают `null`, поэтому
  оба варианта доходят до `@NotBlank` и возвращают существующий ответ
  `400` с ошибками полей. Обязательные поля DTO ответа имеют non-null типы.
- Веб-слой Spring Boot использует Jackson 3 и автоматически подключает
  `tools.jackson.module:jackson-module-kotlin` из classpath. BOM Spring Boot
  задаёт версию 3.1.7. Сохраняйте `com.fasterxml.jackson.core:jackson-databind`
  (2.21.7) и `jjwt-jackson` для JJWT 0.13.0. Jackson 2 также используют
  существующие участки Java-кода и тесты.
- JPA-сущности объявляйте обычными Kotlin-классами с `@Entity` и явными
  `@field:` для маппинга полей. Плагин `jpa` (Kotlin 2.3.21) генерирует
  конструктор без аргументов и открывает классы и методы для Hibernate.
  Идентификатор допускает `null` до вставки. Временные поля устройства
  заполняются JPA callback-методами, а DTO строится из сохранённой сущности.
  [Документация Kotlin о плагине JPA](https://kotlinlang.org/docs/kotlin-jpa-plugin.html)

На JDK 25.0.5.0.3 команда `./mvnw -B clean test` выполнила 81 тест на H2
без ошибок, падений и пропусков. `DeviceFlowTest` (5 тестов) проверил JSON,
валидацию, конкурентную регистрацию, изоляцию владельцев и ленивую
инициализацию прокси Hibernate. `AuthFlowTest` (11 тестов) прошёл с JJWT
и Jackson 2.

`./mvnw -o -B -DskipTests package` собрал исполняемый JAR с обеими
версиями Jackson. На временном PostgreSQL 17.12 JAR запустился с
`spring.jpa.hibernate.ddl-auto=validate`. Flyway применил 22 миграции
до V23, `GET /api/v1/health` вернул `200 OK` и `{"status":"ok"}`.
Команда `./mvnw -o -B -Dtest=DeviceFlowTest,AuthFlowTest test` выполнила
ещё 16 тестов на выделенной базе PostgreSQL 17.12 с тем же режимом
валидации схемы. Ошибок, падений и пропусков — 0.

## Предметные области

В [#83](https://github.com/lsdoggy/pet-care-v2/issues/83) на Kotlin перенесены
`pet`, `vet`, `task`, `food`, `shopping`, `notification`, `auth`, `user`
и обработка JWT из пакета `security`. Java FlowTest запускаются через Maven
на JDK 25.

- Входные DTO принимают отсутствующие поля и явный `null`. Ограничения
  Jakarta Validation с `@field:` проверяют обязательные поля, а сервисы
  применяют правила PATCH отдельно для каждого ресурса.
- Kotlin DTO с `@JvmRecord` сохраняют имена полей и Java-аксессоры записей.
  Ветзаписи используют Jackson 2 для метаданных вложений и Jackson 3 для
  сохранённых ответов идемпотентных запросов. Регрессионный тест сравнивает
  хеш нового DTO с хешем того же запроса в формате Java record.
- JPA использует прежние имена таблиц и столбцов, связи, конвертеры перечислений
  и Hibernate `ddl-auto=validate`. Даты рождения и ветеринарных записей
  используют `LocalDate`, сроки задач и время приёмов используют `Instant`.
- Тесты Web Push и Expo подставляют транспорт или мок HTTP-клиента. Тесты
  восстановления аккаунта и пароля подставляют отправитель почты. В тестовом
  профиле отправители Expo и FCM отключены.

Локальные прогоны `./mvnw -B clean test` на Linux, JDK 25.0.5.0.3, с H2
в режиме PostgreSQL:

| Порция | Тестов | Ошибки, падения, пропуски |
| --- | ---: | --- |
| `pet`, `vet` | 81 | 0 |
| `task`, `food`, `shopping` | 81 | 0 |
| `notification` | 82 | 0 |
| `auth`, `user`, JWT и итоговый diff | 82 | 0 |

На отдельном PostgreSQL 17.12 Flyway применил 22 миграции до V23, а Hibernate
провалидировал схему. Через `./mvnw -o -B -Dtest=… surefire:test` повторно
запущены `PetFlowTest`, `VetFlowTest`, `CareTaskFlowTest`, `FoodShoppingFlowTest`,
`NotificationPersistenceTest`, `WebPushFlowTest`, `AuthFlowTest`,
`PasswordResetFlowTest` и `DeviceFlowTest` из итоговой сборки. Прошёл 61 тест
без ошибок, падений и пропусков.

## Завершение переноса

В [#81](https://github.com/lsdoggy/pet-care-v2/issues/81) перенесены точка
входа, конфигурация Spring Security, обработчики ошибок и файловое
хранилище. Исполняемый JAR продолжает запускаться через
`com.petcare.backend.BackendApplication`. Проверки доступа, CORS, структура
ошибок API и защищённые URL файлов сохранены. Flyway использует прежние
миграции, Hibernate запускается с `ddl-auto=validate`.

На Linux с JDK 25.0.5.0.3 команды `./mvnw -B clean test` и
`./mvnw -B package` выполнили по 82 теста на H2 без ошибок и пропусков.
В манифесте JAR проверен `Start-Class: com.petcare.backend.BackendApplication`.
На отдельном PostgreSQL 17.12 Flyway применил 22 миграции до V23.
JAR прошёл проверку схемы Hibernate и вернул `200 OK` с
`{"status":"ok"}` на `GET /api/v1/health`. Дополнительно проверены ответ
`401` для запроса без JWT, JSON ошибки при неверном пароле и CORS для Expo.
Точка останова в Kotlin-контроллере сработала через `jdb` и JDWP.
На второй базе PostgreSQL с `ddl-auto=validate` прошёл 61 интеграционный
тест из тех же девяти наборов, что и на этапе [#83](https://github.com/lsdoggy/pet-care-v2/issues/83).

На Node.js 26 web прошёл сборку и линтер с предупреждениями, повторный
прогон Vitest выполнил все 32 теста. При первом прогоне один тест навигации
после сброса пароля не прошёл. В mobile прошли 53 теста Vitest, проверка
типов и экспорт JS-бандлов Expo для Android и iOS. В Chrome проверены
вход, главная страница и создание питомца через web и Expo web. Каждый
клиент отобразил питомца, созданного другим, из общей базы PostgreSQL.
Запуск на Android и iOS и подключение отладчика через интерфейс VS Code
остаются за границами этого прогона.

GitHub Actions выполнил задачи backend, web и mobile для
[PR #88](https://github.com/lsdoggy/pet-care-v2/pull/88).
[Прогон с изменениями кода](https://github.com/lsdoggy/pet-care-v2/actions/runs/46305937470).

## Контракты для сохранения

| Область | Проверяемое поведение | Тесты |
| --- | --- | --- |
| PATCH | Частичное редактирование сохраняет пропущенные поля. В покупках явный `null` сохраняет название. У питомца пол сбрасывается значением `UNKNOWN`, а у ветприёма текстовая причина очищается пробельной строкой. | `CareTaskFlowTest`, `FoodShoppingFlowTest`, `PetFlowTest`, `VetFlowTest` |
| Изоляция владельцев | Чужие питомцы, задачи, ветеринарные записи и товары возвращают `404` в проверяемых операциях. Чужую покупку нельзя изменить или выполнить с пополнением. | `PetFlowTest`, `CareTaskFlowTest`, `VetFlowTest`, `FoodShoppingFlowTest` |
| Завершение задачи | Первый вызов для задачи с повтором возвращает новую задачу `PENDING`. Повторный вызов возвращает исходную `DONE` без создания ещё одной задачи. Для кормления повторный вызов сохраняет остаток. | `CareTaskFlowTest`, `FoodShoppingFlowTest` |
| Покупка с пополнением | Успешная операция меняет состояние покупки и остаток связанного товара. Повтор сохраняет `purchasedAt` и остаток. Попытка пополнить запас из несвязанной покупки возвращает `400`, покупка остаётся открытой. | `FoodShoppingFlowTest` |
