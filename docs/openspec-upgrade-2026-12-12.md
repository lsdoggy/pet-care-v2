# Проверка OpenSpec 2.4.0 — 12 декабря 2026

## Версия и область работ

Стабильный релиз на дату проверки: [v2.4.0](https://github.com/Fission-AI/OpenSpec/releases/tag/v2.4.0), опубликован 11 декабря 2026 в 22:49 UTC (12 декабря по Москве). Проверен также npm dist-tag `latest`: `2.4.0`.
Официальный порядок: обновить CLI, затем выполнить `openspec update`. См. [CLI reference](https://github.com/Fission-AI/OpenSpec/blob/v2.4.0/docs/cli.md).

В репозитории нет зависимости OpenSpec или зафиксированной версии CLI. Документация вызывает внешний `openspec`/`openspec.cmd`; прежнюю версию на компьютерах разработчиков определить по Git невозможно. Проверки выполнены отдельно установленным CLI **2.4.0**. В документации указана точная версия для внешней установки; новая npm-система проекта и корневой lock-файл не добавлялись. Обновление локальных установок разработчиков остаётся отдельным действием.

## Безопасное обновление инструкций

Перед выполнением `update` запущен `openspec update --dry-run --json` в изолированной копии: домашний каталог `/home` скрыт через bubblewrap, окружение очищено, HOME и XDG_CONFIG_HOME/XDG_DATA_HOME/XDG_CACHE_HOME направлены в отдельный пустой каталог, остальная файловая система доступна только для чтения. CLI установлен с `--ignore-scripts`; проверены проектные манифесты и tracked-файлы настроек до запуска. На этой среде отдельное сетевое пространство имён недоступно; сеть не изолирована. Для изолированных запусков отключены telemetry и update check.

План: `changes: []`, `notes: []`, `failures: []`, `asks: true`. Добавлений, удалений и путей вне проекта нет. `asks: true` не означает готовую интеграцию.

Сгенерированных интеграций в проверенной ревизии нет. `openspec update` дважды завершился с кодом 0 и сообщением `No configured tools found`. Повторный dry-run вернул тот же пустой план. Инструкции не регенерировались; командные правила, существующие настройки и спецификации сохранены. `openspec init` не запускался. Новые workflows, presets, stores и lifecycle actions не включались. Установка интеграции на машинах разработчиков требует доступа к их фактической конфигурации и не считается выполненной этим PR.

## Выполненные проверки

- `openspec validate --all --strict --no-interactive --json` до изменения: 15/16, ошибок: 1; после: 15/16, ошибок: 1.
- Существующая команда из `openspec/README.md`: `openspec validate --specs --strict --no-interactive --json` — 10/11. У требования «Идемпотентное создание записи и загрузка вложения» в veterinary-care отсутствует `#### Scenario`; это ошибка исходной ревизии, подтверждённая также CLI 2.1.1 (не утверждается, что эта версия ранее была установлена у пользователя).
- `validate --all`: пять alpha-changes проходят, одна из 11 спецификаций не проходит. Информационное предупреждение alpha-private-data об отказе повторного archive отражает уже интегрированную дельту; она не применялась повторно.
- Дополнительная `openspec validate --archived --strict --no-interactive --json` — не прошла: в архивном `2026-11-13-unify-web-mobile-task-and-purchase-behavior` две незавершённые задачи (14/16). Состояние архива сохранено.
- Пять alpha-changes уже интегрированы по `openspec/README.md`; они не применялись повторно и не перемещались в archive.

Backend-тесты, web/mobile-сборки, мобильные устройства и развёртывание не запускались: PR меняет только документацию внешнего CLI. Прохождение CI не заявляется. PR остаётся draft до разбора существующей ошибки спецификации.

### Оставшиеся действия по issue #89

1. На машине разработчика выполнить обновление существующего внешнего CLI до 2.4.0 и проверить `openspec --version`.
2. Исправить формат отсутствующих сценариев veterinary-care, сохранив все существующие правила идемпотентности; повторить обе строгие проверки. В рамках этого PR требования намеренно сохранены побайтно.
3. Проверить реальную готовность двух задач архива; не помечать их выполненными без подтверждения.
4. Если локально настроена интеграция, отдельно проверить её изолированный dry-run и сохранить командные правила перед update. Не запускать init для создания новой интеграции в рамках этого обновления.

## Сохранность спецификаций и изменений

Списки файлов до/после и SHA-256 совпали. Ни один исходный файл спецификаций, active changes, архива или конфигурации OpenSpec не изменён. `openspec/README.md`, если присутствует, дополнен только инструкцией по CLI после сравнения исходного снимка.

Ниже один общий список **до = после** для исходных файлов спецификаций и изменений; одинаковая контрольная сумма относится к обеим сторонам сравнения.

| Исходный файл (до = после) | SHA-256 (до = после) |
| --- | --- |
| `openspec/changes/alpha-android-push/.openspec.yaml` | `2e91af4681be83038a92e715cfb64d8067b4c8399c2b25074da27a778869f3aa` |
| `openspec/changes/alpha-android-push/design.md` | `d6af41b0c3ce9ca9b5e71fb03323110601639653e200b556deb31b01359f4595` |
| `openspec/changes/alpha-android-push/proposal.md` | `d808864571a68bd9a0a7aa1ac46cf5de98629ef253345e3e21684e6dd80bf3c7` |
| `openspec/changes/alpha-android-push/specs/notifications/spec.md` | `6200f9dfd2368b26a39546e463c9a21958c950db3df0c4e3ca91bd65a941f5d0` |
| `openspec/changes/alpha-android-push/tasks.md` | `d1fb10b7d3a12e0b695d473ca33a75182ad633dfd908e8fd0f59d54ef9581fa4` |
| `openspec/changes/alpha-email-recovery/.openspec.yaml` | `2e91af4681be83038a92e715cfb64d8067b4c8399c2b25074da27a778869f3aa` |
| `openspec/changes/alpha-email-recovery/design.md` | `65c3269ecd975a92bc1a6a321fdbffc520faab7d58bd9477197d3a07489ad902` |
| `openspec/changes/alpha-email-recovery/proposal.md` | `67e3cb43f7d6c3e4580b065a1226cdcbf9d0c963ec91c25422cfa9176f210f79` |
| `openspec/changes/alpha-email-recovery/specs/authentication/spec.md` | `21726992ac3bf312497d01502fad581345d048432dfde0d552fe08bac441488b` |
| `openspec/changes/alpha-email-recovery/tasks.md` | `efe979b03a1e4e24d904818d00c1f8183b048ddaa733763ab6e9dd9027fa27c8` |
| `openspec/changes/alpha-iphone-web-push/.openspec.yaml` | `2e91af4681be83038a92e715cfb64d8067b4c8399c2b25074da27a778869f3aa` |
| `openspec/changes/alpha-iphone-web-push/design.md` | `ca4425180d56f8987df464a475b169ea14309bc6869a031bab40976ee65a255b` |
| `openspec/changes/alpha-iphone-web-push/proposal.md` | `233d904a96a8e0de414d491a3180dff9e0e24650fc6214b1089548e4e721c752` |
| `openspec/changes/alpha-iphone-web-push/specs/notifications/spec.md` | `113d4a93cd0eb7128172c5f06aa80c1d723e85f859ac7c58e737ba19a031dbdb` |
| `openspec/changes/alpha-iphone-web-push/tasks.md` | `84410b63dd2ea0cb8bf4662c4bcaf6e8726cee2c5bacb1f8752987e4589b3fa9` |
| `openspec/changes/alpha-private-data/.openspec.yaml` | `2e91af4681be83038a92e715cfb64d8067b4c8399c2b25074da27a778869f3aa` |
| `openspec/changes/alpha-private-data/design.md` | `9e8583ec425ca5d7608ac920913fbe5056b5e7021bf7317c0c26512a40a352c8` |
| `openspec/changes/alpha-private-data/proposal.md` | `bb9cac7dac02c3b2b6c5c9d381ecd77532c375cca999bc861e653aec60d6b2b8` |
| `openspec/changes/alpha-private-data/specs/api-platform/spec.md` | `3321207e4441265232cf9133de0570e7ecf926af39e572188290daa5273c92e7` |
| `openspec/changes/alpha-private-data/tasks.md` | `efbeadc3c594e953133a260417ad437d5ae9a49f754e09bc4d63b757a621d5f9` |
| `openspec/changes/alpha-production-operations/.openspec.yaml` | `2e91af4681be83038a92e715cfb64d8067b4c8399c2b25074da27a778869f3aa` |
| `openspec/changes/alpha-production-operations/design.md` | `5b9569f454ee4c6e0f070f90dbff15038ca72fa160002e81c021041a4cd217c7` |
| `openspec/changes/alpha-production-operations/proposal.md` | `b2f9feb343b240ed6948147883f5f36bd027bd6cb99aafa462ea57eefe0d94c3` |
| `openspec/changes/alpha-production-operations/specs/alpha-operations/spec.md` | `0ba4873380f0249e3af22dc05b9992d03824721eaaa4ba7c42083041f4beb29a` |
| `openspec/changes/alpha-production-operations/tasks.md` | `bd66fcfa69cb795e22cb8299010c87d797a1cfb9066d9fe682f041696c8479d1` |
| `openspec/changes/archive/.gitkeep` | `e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855` |
| `openspec/changes/archive/2026-11-13-unify-web-mobile-task-and-purchase-behavior/.openspec.yaml` | `81efc95b309487579cc63ceff200744cbd9fab2401597cbbdcf38d0cb54bace8` |
| `openspec/changes/archive/2026-11-13-unify-web-mobile-task-and-purchase-behavior/design.md` | `497f833f4476b34a50095b78dea8417cc8a8cb91067655a8dc0d9305400afacd` |
| `openspec/changes/archive/2026-11-13-unify-web-mobile-task-and-purchase-behavior/proposal.md` | `c25f7c1207564132a03e935645ff752003ac03f2a956eefe558407befe694f4c` |
| `openspec/changes/archive/2026-11-13-unify-web-mobile-task-and-purchase-behavior/specs/mobile-client/spec.md` | `9903908197e220cc4eed54d33d148f4a05720add53167caf90ca40ef359d9fd3` |
| `openspec/changes/archive/2026-11-13-unify-web-mobile-task-and-purchase-behavior/specs/web-client/spec.md` | `937efa5d43736f327fefd47dca9fd250ce691dcd72f233313379f96bec26f8e3` |
| `openspec/changes/archive/2026-11-13-unify-web-mobile-task-and-purchase-behavior/tasks.md` | `4be58ed62cc3e491653bed907bc1a0dc40586a7d96491e01ef239a6101a4c27a` |
| `openspec/changes/archive/2026-11-13-unify-web-mobile-task-and-purchase-behavior/ui-tooling.md` | `5fe7cbc970fd1261f3b34ea86e15092ab9c7ca843e8fabba5c7230cca9af9bc7` |
| `openspec/changes/archive/2026-11-13-unify-web-mobile-task-and-purchase-behavior/verification.md` | `da07be10a356fb3cc6279ef1f8e351ef0d4f4cb6e2cb772ec6520cbfd4edd1d9` |
| `openspec/config.yaml` | `f0082e9c22e8ce1d611c0f3b4d4915ce445e7ff2553cda6b713b6c25f390984c` |
| `openspec/specs/.gitkeep` | `e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855` |
| `openspec/specs/alpha-operations/spec.md` | `8aa87ec60ba3d37f64d06254efac9152824ca7d537de532833a8d167de8482c7` |
| `openspec/specs/api-platform/spec.md` | `9a0f3fe3bc61eaf7868b5f11dae7eb76f23a3df4e479395280cda924816cf671` |
| `openspec/specs/authentication/spec.md` | `0efddd8476ffe68438483c686c3557c3d815ece01f6eae501023213717e3bba4` |
| `openspec/specs/care-tasks/spec.md` | `c9c16ed3c8bf09df4e4978330b17fec72712cd764cf02c8d717a9b41ff4dcfbe` |
| `openspec/specs/food-inventory/spec.md` | `aa0c1f1d8964a7dedea25c3cecf42b0f4e863c68624863ddf5d13a628d74017f` |
| `openspec/specs/mobile-client/spec.md` | `7e93b979b1bff89b82f03e623986c883804f4188d7d22098d2c14e0ce7c77bcd` |
| `openspec/specs/notifications/spec.md` | `2187dc9d0aeee60b68f8aab6a1a5863664efdf268836f4a4236a04a77eb6f9fa` |
| `openspec/specs/pet-profiles/spec.md` | `62bbef056dc6b2ef4faefaeca64a3ea4d7dd50496d6b082e9413cc49cea0e810` |
| `openspec/specs/shopping-list/spec.md` | `5081d0385d418f1d5472baa682277f160064070c2ed3afff9d85a7c68b9746ef` |
| `openspec/specs/veterinary-care/spec.md` | `056e8199ed25cd6ef8d48d8530883d4fc04adf84193853ccc23cb5ec25d79871` |
| `openspec/specs/web-client/spec.md` | `13dd7291d5843f963210f2010da50336e4e3f92185c1f9ccb307596c34f8bd8d` |

`git diff --check` выполнен перед публикацией PR. Повторный `update` не создал изменений файлов. Слияние оставлено владельцу проекта.
