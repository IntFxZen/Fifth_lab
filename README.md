# Сеть / 05

## Блохин Илья, 3824Б1ПР3

Приложение для определения пропускной способности телекоммуникационной сети на **Kotlin Multiplatform + Compose Multiplatform**.
Поддерживаются Desktop (macOS, Windows, Linux), Android, iOS и Web (WebAssembly).
Модель, алгоритм и интерфейс общие для всех платформ; работа с файлами реализована через `expect` / `actual`.
Сервер и база данных не требуются.

## Возможности

- Генерация связной сети со степенью каждого узла 3: чётное число узлов от 4 до 30.
- Загрузка и сохранение топологии в JSON.
- Отображение сети, редактирование ёмкости и фоновой нагрузки узлов и линий.
- Добавление и удаление линий, выбор источника и получателя.
- Расчёт максимального потока и выделение элементов минимального разреза.

## Требования

- JDK 17; Gradle Wrapper включён в проект.
- Для Android: Android SDK 35 и переменная `ANDROID_HOME` либо `sdk.dir` в локальном `local.properties`.
- Для iOS Simulator: macOS на Apple Silicon и Xcode с установленным iOS Simulator.
- Для Web: современный браузер с поддержкой WasmGC.

При первой сборке нужен Интернет для загрузки зависимостей. Откройте корневую папку проекта в IntelliJ IDEA или Android Studio.
На Windows используйте `gradlew.bat` вместо `./gradlew`.

## Desktop

```sh
./gradlew :composeApp:run
```

Сборка приложения со встроенной Java:

```sh
./gradlew :composeApp:createDistributable
```

Результат находится в `composeApp/build/compose/binaries/main/app/`.
Установщик для текущей ОС создаёт задача `:composeApp:packageDistributionForCurrentOS`.

## Android

```sh
./gradlew :composeApp:assembleDebug
```

APK: `composeApp/build/outputs/apk/debug/composeApp-debug.apk`.
Установка на подключённое устройство или запущенный эмулятор:

```sh
adb install -r composeApp/build/outputs/apk/debug/composeApp-debug.apk
adb shell am start -n ru.lab.network/.MainActivity
```

## iOS Simulator

```sh
./iosApp/build-simulator.sh
xcrun simctl install booted iosApp/build/NetworkAnalyzer.app
xcrun simctl launch booted ru.lab.network.ios
```

Перед установкой запустите один iPhone Simulator. Скрипт собирает Kotlin framework и нативное приложение с UIKit-оболочкой.
Kotlin/Native и LLVM загружаются при первой сборке.
Для физического iPhone предусмотрена цель `iosArm64`; сборка и установка оболочки на устройство потребуют настройки Apple-подписи.

## Web

```sh
./gradlew :composeApp:wasmJsBrowserDevelopmentRun
```

Адрес локального сервера отображается в выводе Gradle, обычно это `http://localhost:8080`.
Production-сборка:

```sh
./gradlew :composeApp:wasmJsBrowserDistribution
```

Результат: `composeApp/build/dist/wasmJs/productionExecutable/`. Раздавайте эту папку через HTTP, а не открывайте `index.html` как локальный файл.

## Математическая модель

Пропускная способность определяется как максимальный поток между одной парой узлов по алгоритму Эдмондса — Карпа.
Ограничения узлов, включая источник и получателя, учитываются разделением вершины на вход и выход.
Линии двунаправленные; поток может распределяться по нескольким путям.

| Оценка | Используемая ёмкость |
| --- | --- |
| Оптимальная | Полная ёмкость узлов и линий |
| Реальная | Ёмкость за вычетом фоновой нагрузки |

Это выбранная учебная модель, а не измерение скорости реального подключения.
Фоновые нагрузки узлов и линий задаются независимо. Все значения — целые числа в Мбит/с.
Пример `examples/demo.json` для R1 → R7 даёт 300 Мбит/с и 220 Мбит/с соответственно.
Минимальный пример `examples/two-nodes.json` даёт 100 Мбит/с и 70 Мбит/с.

Генератор создаёт степень 3. При ручном редактировании допускается степень меньше 3, о чём интерфейс предупреждает.
Не поддерживаются петли, дублирующиеся линии, степень выше 3 и неизвестные поля JSON.
При изменении параметров предыдущий результат сбрасывается. Автоматического сохранения нет; выбранные источник и получатель не входят в файл топологии.

## Тесты

```sh
./gradlew :composeApp:desktopTest
```

Тесты проверяют ограничения ёмкости, баланс потока, минимальный разрез, разрывы сети, валидацию и JSON.
Результаты на случайных небольших графах сравниваются с полным перебором разрезов.

## Структура проекта

```text
composeApp/src/
  commonMain/    # Модель, валидация, JSON, генератор, алгоритм и интерфейс
  commonTest/    # Общие тесты
  desktopMain/   # JVM-точка входа и файловые диалоги
  androidMain/   # Activity и системный выбор файлов
  iosMain/       # ComposeUIViewController и файловые диалоги iOS
  wasmJsMain/    # Web-точка входа и файловые операции браузера

iosApp/          # Нативная UIKit-оболочка и скрипт сборки Simulator
examples/        # Примеры топологий
gradle/wrapper/  # Gradle Wrapper
```

Версии: Kotlin 2.2.21, Compose Multiplatform 1.9.3, Gradle 8.13, Android Gradle Plugin 8.10.1.
