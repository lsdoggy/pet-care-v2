# Тестовая сборка iOS для Firebase Test Lab

Workflow **iOS IPA** собирает `pet-care-ci.ipa` для физического iPhone на
macOS-раннере GitHub Actions. Первый прогон запускается из pull request с новым
workflow. После появления workflow в `main` его можно запустить через
**Actions → iOS IPA → Run workflow** или командой:

```bash
gh workflow run ios-ipa.yml --repo lsdoggy/pet-care-v2 --ref main
```

В успешном прогоне скачайте артефакт **pet-care-ios-ipa**, распакуйте его и
проверьте контрольную сумму командой `shasum -a 256 -c SHA256SUMS`. Артефакт
хранится 7 дней. Сборка содержит JavaScript и использует идентификатор
`com.lsdoggy.petcare.ci`. Она подписана локальной подписью `codesign --sign -`
без профиля Apple. Приём такого IPA и запуск на устройстве нужно подтвердить
первым прогоном Robo в Test Lab.

В отдельном тестовом проекте Firebase запустите Robo для iOS. В Google Cloud CLI
с компонентом `beta` следующий вызов отправит IPA и запустит тест на одном
устройстве по умолчанию. Подставьте идентификатор тестового проекта:

```bash
gcloud beta firebase test ios run \
  --project=FIREBASE_TEST_PROJECT_ID \
  --type=robo --app=pet-care-ci.ipa --timeout=5m
```

Сборка использует `https://petcare-ci.invalid` для проверки запуска и экранов до
входа. Для сценариев после входа нужен отдельный тестовый API с синтетическими
данными. APNs в этот прогон не входит. Перед запуском проверьте квоту тестового
проекта. [Robo для iOS](https://firebase.google.com/docs/test-lab/ios/robo-ux-test),
[параметры CLI](https://docs.cloud.google.com/sdk/gcloud/reference/beta/firebase/test/ios/run),
[квоты Test Lab](https://firebase.google.com/docs/test-lab/usage-quotas-pricing).
