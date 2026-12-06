# Обход — DPI-bypass для Android

Аналог DreddZapret по функционалу, на Android. Обходит DPI-блокировки локально, **без внешнего сервера**: трафик не покидает устройство.

- **Без root.** Используется `VpnService` только как разрешённый в системе способ перехватить пакеты. Это локальный туннель, данные никуда не отправляются.
- **Движок:** [ByeDPI](https://github.com/hufrea/byedpi) (локальный SOCKS5-обходчик) + [hev-socks5-tunnel](https://github.com/heiher/hev-socks5-tunnel) (tun2socks в процессе приложения). Оба под MIT.
- **UI:** Jetpack Compose, Material 3, светлая/тёмная тема, адаптивные иконки.

## Как это работает

```
Приложения → tun (VpnService) → hev-socks5-tunnel → 127.0.0.1:1080 (ByeDPI) → интернет
```

`ByeDPI` применяет стратегии обхода (split, disorder, fake, oob, tlsrec, авто-режим) к исходящим соединениям. Никакого прокси-сервера снаружи нет.

## Сборка APK

Сборка идёт в GitHub Actions — локально Android SDK не нужен.

1. Запушить в репозиторий (workflow `.github/workflows/android.yml`).
2. Готовый APK — во вкладке **Actions → артефакт `obhod-release-apk`**. По тегу `vX.Y.Z` он же прикрепляется к Release.

### Подпись и защита от копирования (опционально)

Без секретов собирается debug-подписанный APK без лицензирования. Для релиза задайте секреты репозитория:

| Секрет | Назначение |
|---|---|
| `OBHOD_KEYSTORE_B64` | keystore (`.jks`) в base64 |
| `OBHOD_KEYSTORE_PASSWORD` | пароль хранилища |
| `OBHOD_KEY_ALIAS` | алиас ключа |
| `OBHOD_KEY_PASSWORD` | пароль ключа |
| `OBHOD_LICENSE_PUBKEY` | публичный ключ лицензий (см. ниже) |

`OBHOD_CERT_SHA256` задавать не нужно — он вычисляется из keystore в CI, и сборка сверяет свою подпись сама (анти-тампер).

Создать keystore:
```bash
keytool -genkeypair -v -keystore release.jks -alias obhod \
  -keyalg RSA -keysize 4096 -validity 10000
base64 -w0 release.jks   # -> OBHOD_KEYSTORE_B64
```

### Лицензионные ключи (привязка к устройству)

Приватный ключ лицензий держите **офлайн**, вне репозитория:
```bash
tools/license-keygen.sh init           # создаёт private.pem, печатает OBHOD_LICENSE_PUBKEY
tools/license-keygen.sh issue <ID>     # ID устройства пользователь видит в «Настройки»
```
В приложении: «Настройки» → скопировать «ID устройства» → выдать ключ → вставить в поле. Ключ — ECDSA-подпись (P-256) над ID, проверяется офлайн.

## Защита в сборке

- release собирается с R8 (minify + shrink + обфускация), без исходников в APK;
- сверка подписи сборки (certificate pinning внутри приложения);
- проверка лицензии с привязкой к устройству;
- `dependenciesInfo` отключён, `build-id` убран, пути очищены (`-ffile-prefix-map`).

## Правовое

Обход цензуры — легально во многих юрисдикциях; ответственность за использование на пользователе. Приложение ничего не атакует и не взаимодействует с чужими системами: вся обработка — на устройстве.
