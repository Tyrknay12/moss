# Moss

[English](README.md) · Русский

Маленький и быстрый Android-клиент музыки для собственного сервера **Navidrome** (Subsonic / OpenSubsonic).

<p align="center">
  <img src="docs/screenshots/connect.png" width="240" alt="Экран подключения">
  <img src="docs/screenshots/lyrics.png" width="240" alt="Синхронные тексты">
</p>

- Исполнители, альбомы, плейлисты и избранное; поиск с задержкой ввода.
- Фоновое воспроизведение с медиа-уведомлением, очередь, shuffle/repeat, таймер сна.
- Кеш стриминга и возобновляемые оффлайн-загрузки с менеджером загрузок.
- Синхронные тексты с вашего сервера.
- Тёмная, светлая или системная тема; интерфейс на русском и английском.
- Встроенные обновления из JSON-фида (для установки APK вручную).

## Сборка

```bash
./gradlew :app:assembleDebug
```

APK: `app/build/outputs/apk/debug/app-universal-debug.apk`


## Подключение

Введите адрес Navidrome и войдите по паролю или API-ключу. Обычный `http://` допускается только для приватных адресов локальной сети.

Фид обновлений: `https://raw.githubusercontent.com/Tyrknay12/moss/main/update.json`

## Лицензия

GPL-3.0-or-later. См. [LICENSE](LICENSE).

## Статус проекта

Это личный проект для собственного использования. Я редко отвечаю на issues и pull requests, но если хочется большего — форкайте.
