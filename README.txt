Pulse Cosmetics — Fabric 1.21.4

Содержимое из PulseVisuals_All.rar:
- wings: 13
- cape: 15
- hat: 13
- bodywear: 11
- pet: 12
- graffiti: 20
- emote: 13
Итого: 97.

Управление:
- C — открыть/закрыть меню косметики.
- В каждой категории можно выбрать одну позицию.
- Выбранные wings/cape/hat/bodywear/pet могут использоваться одновременно.
- Нажатие на эмоцию сразу запускает её; повторное нажатие снимает.
- Graffiti присутствуют в каталоге и сохраняются как выбранные, но они не рендерятся на теле игрока.

Технически:
- Геометрия читается напрямую из оригинальных model.json.
- Текстура берётся из Base64 texture оригинальной модели.
- Учитываются scale/x/y/z/yaw/pitch/roll, bone pivots/rotation, inflate и per-face UV.
- Поддерживаются rotation/position/scale animation channels.
- Анимации считаются по System.nanoTime(), а не по 20 TPS.
- Питомец рендерится отдельно в мире и плавно следует за игроком.
- Плащи поддерживают статические и capeAnimation vertical-strip textures.
- Выбор сохраняется в config/pulse_cosmetics.json.

Сборка:
1) Java 21.
2) Gradle wrapper 8.11+ (у тебя уже был создан для предыдущего проекта).
3) gradlew clean build
4) JAR: build/libs/pulse-cosmetics-2.0.0.jar

Если распаковываешь поверх уже существующего проекта с рабочим gradle wrapper,
сохрани папку gradle/wrapper и gradlew/gradlew.bat от него.
