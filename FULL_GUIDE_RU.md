# VolleyCore: краткое руководство

`VolleyCore` - volleyball-плагин для Paper/Spigot с аренами, командами, позициями, настраиваемой физикой мяча и 3D-мячом через ресурспак.

## Быстрый старт

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "C:\Volleyball\test-server\Start-Test-Server.ps1"
```

Подключение локально:

```text
127.0.0.1:25565
```

Создать арену:

```text
/vc arena create test
```

Выделите всю площадку WorldEdit/FAWE, нажмите в GUI `Apply WorldEdit Split`, затем `Save Arena`.

## Команды

Арены:

```text
/vc arena list
/vc arena create <id>
/vc arena edit <id>
/vc arena delete <id>
```

Команды игроков:

```text
/vc team create <name>
/vc team invite <player>
/vc team accept <team>
/vc team leave
/vc team captain <player>
/vc team disband [name]
/vc team info
```

Мяч:

```text
/vc spawnball
/vc ball scale <0.15-1.5>
/vc ball tune <key> <value>
/vc bot on [red|blue]
/vc bot off
/vc guide
/vc translate
```

`/vc bot on` запускает соло-тренировку на ближайшей арене: вы подаете, а виртуальный бот на противоположной стороне отбивает мяч обратно. Аргумент `red` или `blue` задает сторону бота.

## Настройка арены

GUI `/vc arena create <id>`:

| Кнопка | Назначение |
| --- | --- |
| `Players` | Игроков на команду, 1-6 |
| `Points` | Очки для победы в сете |
| `Sets To Win` | Сетов для победы |
| `Max Sets` | Максимум сетов |
| `Apply WorldEdit Split` | Делит выделение на две половины и сетку |
| `Preview` | Включает/выключает превью |
| `Save Arena` | Сохраняет арену |
| `Cancel` | Отмена |

Auto-split режет длинную ось выделения. Ширина по длинной оси должна быть нечетной, чтобы центральная полоса стала сеткой шириной 1 блок.

## Match Flow

1. Капитан создает команду через `/vc team create <name>`.
2. Капитан первым заходит на свободную сторону арены.
3. Игрокам открывается lineup-меню.
4. Капитан назначает позиции.
5. Капитан нажимает ready-предмет в хотбаре.
6. Когда обе стороны ready, матч стартует.

Команды сохраняются в `plugins/VolleyCore/teams.yml`.

Капитан не может закрыть меню расстановки, пока всем игрокам стороны не назначены позиции.

## Позиции

Слоты:

```text
BACK_RIGHT
FRONT_RIGHT
FRONT_CENTER
FRONT_LEFT
BACK_LEFT
BACK_CENTER
```

Сокращенные составы используют меньше слотов: от `1v1` до `6v6`.

## Ротация

Ротация срабатывает при смене права подачи. Если очко выигрывает команда, которая до этого принимала, она получает подачу и перед следующим розыгрышем сдвигается по позициям. Игрок, пришедший в первый слот раскладки, становится подающим.

Для сокращенных составов используется их текущая схема позиций, поэтому `1v1` не вращается, `2v2` меняет игроков местами, а `3v3-6v6` вращаются по доступным слотам.

## Ограничения движения

В активном матче нельзя:

```text
переходить через сетку
убегать дальше лимита своей стороны
входить на арену без команды
```

Лимит:

```yml
rules:
  sideLeashBlocks: 7.0
```

Подающий получает дополнительный коридор за своей половиной до начала розыгрыша.

## Мяч

Мяч:

```text
ItemDisplay, не Slime
модель volleycore:ball из ресурспака
серверная физика
frozen до первого удара после подачи
hit-scan по действию игрока
```

При старте плагин чистит зависшие мячи и табло рядом с сохраненными аренами.

## Управление

Во время матча хотбар превращается в панель приёмов:

| Слот | Предмет | Действие |
| --- | --- | --- |
| 1 | `Receive` | Приём |
| 3 | `Set` | Пас |
| 5 | `Attack` | Атака, заряд через ЛКМ в прыжке |
| 7 | `Block` | Автоблок у сетки в прыжке |
| 9 | `Serve` | Поставить frozen-мяч и подать |

Выберите предмет, затем играйте по мячу. Для блока клик не нужен: выберите `Block`, прыгните у сетки, и контакт с мячом в зоне рук сработает автоматически. Предметы можно переставлять только внутри хотбара; в основной инвентарь, offhand или наружу их утащить нельзя.

Когда способность выбрана в руке, игрок видит легкую клиентскую ауру ее радиуса. Она показывается только ему и только на его половине: у `Set` и `Attack` это передний сектор, у `Receive` круг контакта, у `Block` зона рук у сетки, у `Serve` короткий сектор подачи.

`/vc translate` переключает язык названий и описаний игровых предметов между English и Russian. Если нужно явно выбрать язык, используйте `/vc translate ru` или `/vc translate en`.

Трекаются две vanilla-функции:

| Minecraft | Обычно | В плагине |
| --- | --- | --- |
| `Атаковать/Разрушить` | ЛКМ | `ATTACK_DESTROY` |
| `Использовать/Установить` | ПКМ | `USE_PLACE` |

Без ProtocolLib настоящее удержание кнопки моделируется через короткие окна повторных нажатий.

## Типы ударов

```text
SERVE
UNDERHAND_SERVE
RECEIVE
CONTROLLED_RECEIVE
SET
SOFT_HIT
SPIKE
BLOCK
```

Схема:

| Действие | Результат |
| --- | --- |
| ЛКМ по frozen-мячу | Прямая подача |
| ПКМ по frozen-мячу | Высокая подача снизу |
| ЛКМ на земле | Слабый удар |
| ЛКМ в прыжке, затем еще ЛКМ | Заряженная атака |
| ПКМ | Прием или пас по контексту |
| Shift + ПКМ | Контролируемый прием |
| Повторный ПКМ в прыжке у сетки | Блок |

`SET` работает только если мяч в переднем конусе примерно 100 градусов перед игроком.

## Физика

Файл:

```text
plugins/VolleyCore/gameplay.yml
```

Основные настройки:

| Ключ | Назначение |
| --- | --- |
| `gravity` | Гравитация |
| `horizontalDrag` | Горизонтальное сопротивление |
| `verticalDrag` | Вертикальное сопротивление |
| `maxBallSpeed` | Общий лимит скорости |
| `maxRiseSpeed` | Лимит подъема |
| `maxFallSpeed` | Лимит падения |
| `physicsSubsteps` | Подшаги физики |
| `aimAssist` | Мягкая коррекция направления |
| `verticalAimInfluence` | Влияние pitch |
| `spikeDownforce` | Нисходящая сила атаки |
| `hitRadius` | Игровой радиус попадания по мячу |
| `contactForgiveness` | Допуск к краевому контакту |
| `movementInfluence` | Влияние движения игрока |
| `spinStrength` | Сила подкрутки |
| `courtScaleMin/Max/Exponent` | Масштаб силы под размер корта |
| `botReturnPower` | Сила тренировочного бота |

Тюнинг в игре:

```text
/vc ball tune gravity 0.038
/vc ball tune horizontal-drag 0.994
/vc ball tune vertical-drag 0.988
/vc ball tune max-speed 1.35
/vc ball tune rise-speed 0.95
/vc ball tune fall-speed 1.15
/vc ball tune aim-assist 0.24
/vc ball tune substeps 4
/vc ball tune hit-radius 0.82
/vc ball tune contact-forgiveness 0.30
/vc ball tune movement 0.18
/vc ball tune spin 0.012
/vc ball tune bot-power 0.72
```

Размер:

```text
/vc ball scale 1.0
```

## Счет и правила

Файл:

```text
plugins/VolleyCore/rules.yml
```

```yml
rules:
  maxTouches: 3
  pointsWinBy: 2
  hitDebounceMillis: 250
  sideLeashBlocks: 7.0
```

Очко начисляется при приземлении, ауте или превышении лимита касаний.

## Ресурспак

Тестовый pack:

```text
C:\Volleyball\test-server\resource-pack-host\VolleyCoreBallPack.zip
```

LAN URL сейчас:

```text
http://192.168.178.26:8123/VolleyCoreBallPack.zip
```

## Тестовый сервер

Запуск:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "C:\Volleyball\test-server\Start-Test-Server.ps1"
```

Остановка с backup:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "C:\Volleyball\test-server\Stop-Test-Server.ps1"
```

LAN-адрес:

```text
192.168.178.26:25565
```

Открыть firewall от администратора:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "C:\Volleyball\test-server\Enable-Network-Access.ps1" -HostIp "192.168.178.26" -OpenFirewall
```

## Чеклист теста

```text
arena create/edit/delete/list
WorldEdit split
preview после сохранения
team create/info/disband
lineup и ready
serve item и frozen-мяч
ЛКМ/ПКМ подачи
слабый ЛКМ удар
сет только спереди
Shift+ПКМ прием
заряд атаки
блок у сетки
ограничение выхода с поля
cleanup мяча/табло после рестарта
```
