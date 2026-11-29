# Локальный запуск Pet Care Platform через VS Code

Локальная настройка backend на Kotlin и Spring Boot, web на React и Vite, mobile на Expo.

## 1. Требования к окружению

| Инструмент          | Версия                     | Проверка в терминале VS Code        |
|---------------------|----------------------------|-------------------------------------|
| Java (JDK)          | 25 LTS                     | `java -version`                     |
| Node.js             | 26.x                       | `node -v`                           |
| npm                 | идёт в комплекте с Node   | `npm -v`                            |
| Docker Desktop      | последняя                  | `docker --version`                  |
| Git                 | любая современная         | `git --version`                     |
| Expo Go (телефон)   | 58                         | установить из App Store / Play Store|

> Maven ставить не нужно — в `services/backend` есть обёртка `mvnw`, которая сама скачает нужную версию Maven.

Выполните `./mvnw -version` из `services/backend` и проверьте, что Wrapper
использует JDK 25. Maven сам загружает компилятор Kotlin по версии из
`pom.xml`. Код приложения находится в `src/main/kotlin`, существующие тесты
в `src/test/java`. При наличии Kotlin-тестов Maven компилирует `src/test/kotlin`
перед Java-тестами.

## 2. Открытие проекта

```bash
git clone <URL-репозитория>
code pet-care-v2
```

Открывайте **корень монорепо** (не отдельную папку) — тогда VS Code увидит все три приложения сразу.

Для backend установите расширения:
- **Extension Pack for Java** — поддержка Maven, Java-тестов и подключения отладчика к JVM;
- **Kotlin by JetBrains** — подсветка и навигация по файлам Kotlin. После установки откройте любой файл `.kt`, чтобы активировать расширение. [Документация Kotlin](https://kotlinlang.org/docs/kotlin-lsp.html)

## 3. Настройка терминалов (сплит-экраны)

В VS Code откройте три терминала: `Terminal → New Terminal`, затем разделите панель (иконка «разделить») или используйте вкладку `Ports`. Каждый сервис запускается в **своём** терминале, потому что команды работают постоянно (dev-серверы).

### 3.1. Backend (порт 8080)

Перед запуском backend поднимите PostgreSQL по шагу 3.4.

Терминал 1:
```bash
cd services/backend
./mvnw spring-boot:run        # Windows: mvnw.cmd spring-boot:run
```
Признак готовности: лог `Started BackendApplication.Companion in ... seconds`.

Проверка (в любом другом терминале или браузере):
```bash
curl http://localhost:8080/api/v1/health
# ожидаемый ответ: {"status":"ok"}
```

Остановка: `Ctrl+C` в этом терминале.

#### Запуск JAR и подключение отладчика

Из `services/backend` соберите JAR командой `./mvnw -B package`. Для запуска
с локальным портом отладки выполните:

```bash
java -agentlib:jdwp=transport=dt_socket,server=y,suspend=n,address=127.0.0.1:5005 -jar target/backend-0.0.1-SNAPSHOT.jar
```

В VS Code добавьте следующую конфигурацию в `.vscode/launch.json`.

```json
{
  "version": "0.2.0",
  "configurations": [
    {
      "type": "java",
      "name": "Attach to Pet Care backend",
      "request": "attach",
      "hostName": "127.0.0.1",
      "port": 5005
    }
  ]
}
```

Выберите **Attach to Pet Care backend** в **Run and Debug**. Для отладки
старта замените `suspend=n` на `suspend=y`. Если расширение не привязывает
точку останова в файле Kotlin, используйте командный отладчик JDK
`jdb -attach 5005`. Например, поставьте точку останова командой
`stop in com.petcare.backend.HealthController.health` и вызовите
`GET /api/v1/health`.

### 3.2. Web (порт 5173)

Терминал 2:
```bash
cd apps/web
npm install
npm run dev
```
Откройте http://localhost:5173. На экране входа используйте существующий
аккаунт из локальной базы. Для новой базы создайте тестовый аккаунт по
[инструкции по приглашениям](README.md#приглашения-на-альфу). После входа
откроется главная страница с питомцами. Проверить прокси Vite можно командой
`curl --fail http://localhost:5173/api/v1/health`.

### 3.3. Mobile (Expo)

Терминал 3:
```bash
cd apps/mobile
npm install
npx expo start
```

**Вариант А — телефон (рекомендуется):**
1. Установите на телефон приложение **Expo Go 58**.
2. Телефон и компьютер должны быть в одной Wi-Fi сети.
3. Отсканируйте QR-код из терминала (iPhone — камерой, Android — приложением Expo Go).
4. ⚠️ В файле `apps/mobile/.env.local` замените `localhost` на **IP компьютера в локальной сети**, иначе телефон не достучится до backend:
   ```env
   EXPO_PUBLIC_API_URL=http://192.168.1.XX:8080
   ```
   IP в Linux/macOS: `ip addr` / `ifconfig`; в Windows: `ipconfig`.
   После изменения `.env` перезапустите `npx expo start` с флагом `--clear`:
   ```bash
   npx expo start --clear
   ```

**Вариант Б — эмулятор:**
- Android: установите Android Studio и создайте AVD, затем `npx expo start --android`.
- iOS (только macOS): Xcode Simulator, затем `npx expo start --ios`.

**Вариант В — браузер (быстрый тест без телефона):**
```bash
npx expo start --web
```

### 3.4. PostgreSQL (Docker)

Из корня репозитория запустите локальный PostgreSQL 17. При старте backend
Flyway применит миграции, а Hibernate проверит схему.
```bash
cd infra
docker compose up -d
docker compose ps            # статус healthy
docker compose down          # остановка
```

Для другого локального экземпляра задайте `DB_URL`, `DB_USER` и
`DB_PASSWORD` в терминале запуска backend. `DB_URL` принимает JDBC-адрес.

## 4. Частые проблемы

| Симптом                                   | Причина / решение                                                        |
|------------------------------------------|---------------------------------------------------------------------------|
| Web или mobile сообщает об ошибке сети  | Проверьте запуск backend по шагу 3.1 |
| Порт 8080 занят                          | `lsof -i :8080` (macOS/Linux) / `netstat -ano \| findstr 8080` (Windows), освободите порт |
| Телефон показывает ошибку сети           | Не заменён IP в `.env`, либо телефон и ПК в разных сетях / блокирует firewall |
| Expo не применяет новый `.env`           | Перезапуск с `npx expo start --clear`                                     |
| VS Code не видит Spring Boot             | Установите Extension Pack for Java и выполните `Java: Clean Java Language Server Workspace` |

## 5. Проверка запуска

- [ ] `curl http://localhost:8080/api/v1/health` → `{"status":"ok"}`
- [ ] В web открывается главная страница после входа с локальной учётной записью
- [ ] В Expo открывается список питомцев после входа с локальной учётной записью
