# Dynamic Island для Android

Плавающий «островок» в стиле iPhone Dynamic Island поверх любых приложений: музыка, уведомления, зарядка и таймер — с плавными пружинными анимациями.

![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.0-7F52FF?logo=kotlin&logoColor=white)
![Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)
![License](https://img.shields.io/badge/License-MIT-blue)

## Возможности

| Состояние | Что показывает |
|---|---|
| 🎵 **Музыка** | Обложка, название трека, живой эквалайзер. Тап — полноценный плеер: перемотка, play/pause, следующий/предыдущий трек |
| 🔔 **Уведомления** | Иконка приложения, заголовок и текст нового уведомления. Тап открывает приложение-источник |
| ⚡ **Зарядка** | Пульсирующая молния и процент заряда при подключении кабеля |
| ⏱ **Таймер** | Пресеты 1/5/10/25 минут, кольцо прогресса, пауза/сброс, вибрация и анимация по завершении |
| 🕐 **Ожидание** | Компактная «пилюля» с часами и дышащим градиентным индикатором |

## Анимации

- **Пружинный морфинг окна** — ширина и высота островка анимируются `SpringAnimation` (жёсткость 430, damping 0.82) с лёгким «баунсом», как на iPhone
- **Кроссфейд контента** — `AnimatedContent` со scale/fade, уведомления въезжают сверху
- **Эквалайзер** — бесконечные фазово-сдвинутые анимации столбиков, замирают на паузе
- **Пульс зарядки** — свечение + масштаб молнии
- **Кольцо таймера** — плавно анимируемая дуга на Canvas
- **Seekbar плеера** — кастомный Canvas-слайдер с перетаскиванием

## Жесты

- **Тап** по островку — раскрыть (плеер для музыки, панель для остального)
- **Долгое нажатие** — панель управления (таймер, батарея, музыка)
- **Свайп вверх** или **тап мимо островка** — свернуть
- Автосворачивание через 9 секунд бездействия

## Установка

1. Скачайте APK из [Releases](../../releases/latest)
2. Разрешите установку из неизвестных источников
3. В приложении выдайте разрешения:
   - **Поверх других приложений** — обязательно
   - **Доступ к уведомлениям** — для музыки и уведомлений
   - **Уведомления** (Android 13+) — для сервисного уведомления
4. Нажмите «Запустить островок»

## Сборка из исходников

Требования: JDK 17, Android SDK 34.

```bash
git clone https://github.com/Yarik528/dynamic-island.git
cd dynamic-island
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

## Архитектура

```
app/src/main/java/com/qwen/dynamicisland/
├── MainActivity.kt           # Экран настроек: разрешения, функции, отступ, размер
├── IslandService.kt          # Foreground-сервис: overlay-окно + пружинный ресайз
├── IslandController.kt       # Машина состояний островка, таймер, автосворачивание
├── IslandListenerService.kt  # NotificationListener: медиа-сессии и уведомления
├── IslandBus.kt              # Шина событий (StateFlow/SharedFlow) между компонентами
├── IslandState.kt            # Состояния и размеры островка
├── Prefs.kt                  # SharedPreferences-настройки
└── ui/
    ├── IslandRoot.kt         # Compose-UI всех состояний + жесты + анимации
    └── Theme.kt              # Тёмная тема и палитра
```

**Ключевые решения:**

- Островок — окно `TYPE_APPLICATION_OVERLAY` с Compose внутри. Сервис реализует `LifecycleOwner`, `ViewModelStoreOwner` и `SavedStateRegistryOwner`, чтобы Compose работал вне Activity.
- Размер окна анимируется двумя `SpringAnimation` на `FloatValueHolder`, каждый кадр — `WindowManager.updateViewLayout`. Compose-контент просто заполняет окно, поэтому морфинг плавный и не блокирует касания вокруг островка (`FLAG_NOT_TOUCH_MODAL`).
- Музыка берётся из активных `MediaSession` через `NotificationListenerService` — работает с любым плеером (Spotify, YouTube Music, VLC, браузер…). Позиция трека экстраполируется из `PlaybackState` без лишних запросов.
- `FLAG_WATCH_OUTSIDE_TOUCH` + `ACTION_OUTSIDE` — тап мимо островка сворачивает его, не мешая приложению под ним.

## Стек

Kotlin 2.0 · Jetpack Compose (BOM 2024.09) · Material 3 · Coroutines/Flow · androidx.dynamicanimation · Foreground Service (specialUse) · NotificationListenerService

## Лицензия

[MIT](LICENSE)
