# ТМ3 — промежуточный статус

0.39.8: APK успешно собран и проверен на подпись; UI smoke завершился ошибкой: приложение получило пустой MediaStore cursor, хотя shell видел три тестовых WAV. Не считать релиз стабильным.
0.39.9: Horizon header, Analog rotation, базовые haptic profiles, предпросмотр настроек и проверка Back из EQ.
0.40.0: Widget Studio (Android 12+) с пятью слоями, индивидуальным хранением, перетаскиванием, масштабом, материалами, прозрачностью, общим рендерером и адаптацией к размерам лаунчера. На старых Android сохранены обычные виджеты. Нет полной библиотеки слоёв, пользовательских изображений, группировки, импорта и всех требований полного конструктора.
Дополнительная попытка устранить пустой индекс: прямое чтение доступной папки Music только при разрешении на аудио, пустом индексе и отсутствии сохранённого каталога или SAF. Стабильные ID сохраняются для последующего индекса. Нужна проверка на реальных устройствах.
Muse Lyrics Sync: ручная установка таймкодов, отмена, корректировка времени, локальное сохранение. Нет словной и автоматической синхронизации, записи в теги, полноценного экспорта и волнового редактора.
Убраны точки входа полноэкранного визуализатора. Класс сохранён в исходниках; EQ и волна оставлены.
Пока не завершены: полное визуальное соответствие согласованным макетам; Nebula, Sessions, Portrait, Vinyl Edition, Discovery/Navigator, комплексная Design Studio и Experience, весь набор внутренних окон, системная интеграция, миграция ключей обложек, BASS async/полная проверка playback, полноценные тесты, аппаратная калибровка. Статус 0.40.0 — код в ветке, не подтверждённая стабильная сборка.

## Проверка после сборок
- 0.39.9: подписанный APK собран; UI-артефакт 16442740727 подтверждает три трека, прохождение вложенных папок и фактический возврат EQ → плеер → медиатека. Smoke остановился из-за ложного совпадения с кнопкой «Эквалайзер» на главной странице. Проверка уточнена, не отключена.
- 0.40.0: первая сборка не прошла javac из-за разрешения вызова draw() внутри View. Вызов уточнён как WidgetStudio.draw(). Повторная сборка требуется; стабильность ещё не подтверждена.

0.40.1 (development only): player layout and safe insets, independent upcoming card, adjustable artwork saturation, improved empty-art fallback and hero controls, transport glyph styling/width adaptation, Nebula multicolor response with live BASS FFT when available. CI and device evaluation required. No claim of full design completion.

Development: album identity qualified by artist, conservative old artwork migration, native album sleeve/immersive headers, playlist banners and M3U import/export, LRC export and reading styles. These are implementation changes, pending compilation and UI verification; full acceptance remains open.

Development verification: 906293f1 — build and emulator navigation smoke passed. 4b6641e0 — build passed; UI automation could not obtain /sdcard/window.xml (not evidence of UI acceptance). 89328e61 — build passed, emulator check pending at time of writing. Follow-up fixes: artwork migration tombstones; correct routing of Android tag-write authorization; ordered playlist persistence and M3U export; haptic amplitude/duration with system fallback; widget layer lock and configuration import; UI-dump retries and non-silent fixture. Latest changes require compilation and device tests. Full specification remains a release gate; do not distribute intermediate builds as finished.

Timeline development: native recycled queue with drag handles in sequential mode, left-swipe removal with revision-guarded undo for non-current sequential tracks, multi-selection and save as ordered playlist; shuffle positions show history/current/upcoming, manual rearrangement deliberately unavailable in shuffled mode. Preserve shuffle/history index mapping when moving tracks. New exhaustive index-remapping test in CI. Pending compile and emulator verification. No stable release claim.

Widget Studio development: 9 configurable layers including real quality, progress (refreshed at intervals, not a live seek control), next track and custom text; drawing order, per-layer typography/color/shape, snap grid, artwork background, saved presets, undo/redo and overlap validation. Existing 5-layer configuration remains readable. Design Studio: history for slider, toggle, selection, color and theme profile edits; undo/redo restores exact stored settings. CI verification still required; custom wallpaper/photo import, arbitrary duplicates/grouping, full before/after and complete per-screen editing remain incomplete.
