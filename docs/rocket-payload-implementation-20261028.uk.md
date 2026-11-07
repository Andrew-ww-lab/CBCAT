> 2026-11-07: HIT повністю вилучено з моду: предмети, ракети, рецепти, моделі та реєстрації. Згадки нижче — історія попереднього дизайну, а не поточна функціональність.

> 2026-10-31: HIT effect implementation and its checks have been removed for redesign. Previous HIT behavior and validation below are historical. HIT items/recipes remain; detonation currently only removes the projectile. Large HE appearance restored; Large HEAT uses the medium HEAT payload textures.

# Реалізація першого етапу ракет

Дата: 28.10.2026. Гілка: `codex/radars-5-ea-compat`.
Специфікація: `rocket-stage-1-decisions-20261028.uk.md`.
Оновлено за наступним запитом користувача: правильні текстури всіх ракет,
довший і вужчий розліт кластерів, малий радіус підпалу HIT та широке руйнування
блоків із низькою вибухостійкістю. Підпал 5/8 — поточне початкове налаштування.

## A. Доданий контент

| Ракета | Заряд у крафті | Дія |
|---|---|---|
| Мала димова | Димовий снаряд важкої автогармати | Наявний димовий ефект |
| Середня HIT | Нова термобарична боєголовка HIT | CBC-вибух, миттєва теплова дія, відкидування, прискорене вигорання |
| Велика кластерна | Наявний кластерний снаряд CBCAT | 8 суббоєприпасів, 16 для подвійного заряду |
| Велика FLAK | Наявний великий FLAK-снаряд | Наявний вибух та уламки FLAK |

Для кожної додано lightweight, double fuel і double payload. Нового снаряда
автогармати для HIT немає. Крафт боєголовки: `NNN / NFN / NPN`, де N —
`createbigcannons:nitropowder`, F — `create:nozzle`, P —
`createbigcannons:gunpowder_pinch`. Результат — одна боєголовка; подвійна ракета
споживає дві.

## B. Повторне використання снарядів

Дим використовує `CbcatSmokeCompat`. `FlakEffect` спільний для великого снаряда
та ракети. `ClusterEffect` спільний для кластерного снаряда та ракети й читає
параметри випуску відповідного носія. Ракета має окреме початкове налаштування:
600 тіків життя (30 секунд), конус із півкутом 8°, швидкість — половина
швидкості носія, обмежена 0,5–4 блоками/тік. Розкладка в конусі рівномірна,
прив'язана до напрямку руху; випадкових широких відхилень немає. Підривачі й
дія суббоєприпасів збережені. Звичайний снаряд лишає власні параметри випуску.
Допоміжний снаряд для
штучного запуску його tick не створюється.

Підтримані кластерні типи з реєстру встановленого CBCAT: `ha_smoke`, `ha_he`,
`ha_hef`, `ha_heat` (ключі `tooltip.cbc_at.*`). Це чотири варіанти `cbc_at:cluster`,
а не обіцянка підтримувати довільний майбутній боєприпас. Невідомий тип
відхиляється. У подвійного заряду типи мають збігатися; обидва набори вторинних
підривачів зберігаються, навіть якщо підривачі в наборах відрізняються.

## C. HIT: параметри та час

| Параметр | Звичайна | Подвійний заряд |
|---|---:|---:|
| Потужність CBC-вибуху для блоків | 2 | 3 |
| Потужність CBC-вибуху для сутностей | 4 | 6 |
| Максимальна додаткова теплова шкода, HP | 16 | 24 |
| Радіус підпалу, блоки | 5 | 8 |
| Зовнішній радіус, блоки | 25 | 30 |
| Максимальне додавання швидкості сутності, блоків/тік | 2 | 2,6 |

Потужність вибуху не є радіусом. Значення централізовано у конфігурації та
`HitProfile`; числові підказки читають той самий профіль. Загальний множник
подвійного заряду повторно до таблиці HIT не застосовується. Спадання лінійне:
`max(0, 1 − distance / outerRadius)`, із додатковим множником відкритості цілі.

На детонації виконується один CBC-вибух, один тепловий удар та один навмисний
імпульс. Прискорене вигорання й поширення припиняються на тіку 30. Ефект
видаляється до тіку 50 — це 2,5 секунди загалом при 20 TPS.

## D. Відкидування сутностей і кораблів

Швидкість сутностей береться до CBC-вибуху; його відкидування замінюється
розрахованим HIT-імпульсом. Ураховано knockback resistance, укриття та нульовий
вектор у центрі. Сервер позначає зміну швидкості для синхронізації. Вогнестійкість
діє через тип вогняної шкоди, не прибираючи фізичного імпульсу. Сутностям
надсилаються частинки короткого спалаху без установлення часу горіння.

Sable отримує реальний імпульс через чергу сил і `applyImpulseAtPoint`.
Власна короткочасна черга передає його в `prePhysicsTick`, після внутрішнього
скидання сил Sable. Запис споживається один раз; видалені кораблі та застарілі
записи пропускаються, а під час зупинки сервера черга очищається.
Перетворення точки та вектора виконуються у локальні координати корабля.
Базовий коефіцієнт імпульсу — 40000, помножений на силу профілю та спадання;
це початкове налаштування у фізичних одиницях API. Імпульс не множиться на масу:
реакцію визначають маса й інерція Sable. Прикладення поза центром допускає
обертання. Це один виклик на корабель, а не на кожен його блок.

## E. Вигорання, вода, укриття й очищення

Видиме горіння реалізовано станом ефекту та частинками полум'я/диму, без блоків
звичайного вогню. Тому HIT не запускає самостійну пожежу і не гасить сторонній
вогонь. Частинка `hit_flame` використовує наявну текстуру полум'я та живе лише
два клієнтські тіки, щоб не залишати довгий слід після завершення ефекту.
Перевіряється flammability самого блока, включно з модовими блоками.
Доступні горючі блоки ближньої зони вигорають поступово; сусіднє займання також
обмежене 5/8 блоками. У широкій зоні 25/30 блоків руйнуються відкриті блоки
з вибухостійкістю до 3 включно: скло, деревина, ґрунт та відповідні модові блоки.
Критерій — API вибухостійкості блока, не назва чи закритий список. Камінь із
вибухостійкістю 6 та міцніші стіни залишаються укриттям. Незламні блоки захищені.
Розширене руйнування не створює додаткових CBC-вибухів або повторної шкоди сутностям.
Знищені цим ефектом блоки не дають дропу, включно із синхронним дропом контейнерів.
Знищення додатково перевіряє CBC damage restriction і NeoForge BreakEvent.

Видимість перевіряється після вибуху. Вода перекриває теплову дію; підводний
вибух зберігає лише звичайну поведінку CBC. Тепло не обходить кути. Для сутності
перевіряються три точки. Незавантажені чанки не завантажуються примусово.

Бюджет пошуку — до 8192 кандидатів на ефект за тік; поширення — до 128,
обробка активних блоків — до 512. Загальна межа цих операцій — 16384 на рівень
за тік; окремий резерв залишено для вигорання. Кешований сферичний план пошуку
йде від центру назовні, без повторного повного сканування об'єму щотік.
До 256 відкладених кандидатів за тік перевіряються повторно, якщо внутрішнє
укриття могло вже вигоріти; черга дедуплікована й також зберігається в NBT.
Візуальні ефекти руйнування додатково обмежені 64 блоками на тік на ефект.
За перевантаження частина кандидатів може не встигнути обробитися
до тіку 30; строк вигорання не подовжується.

Початковий світовий центр незмінний. Запалені корабельні блоки зберігаються
за UUID корабля та локальними координатами; їхні частинки рухаються разом із
кораблем. Невідповідність UUID припиняє обробку старого посилання. Час початку,
курсор, черга, відвідані й активні блоки записуються в NBT. Видалення ракети
не припиняє ефект. Прострочений ефект після завантаження видаляється.

## F. Видалення AP

Усі розміри та варіанти AP-ракет стали порожніми стеками. Вони відсутні в
крафті й творчих вкладках; AP-сутності не допускаються до світу. Збережені
AP-ракети в розміщених блоках очищаються разом із порожнім розміщеним блоком;
технічний projectile без вмісту також видаляється. Компенсації та конвертації
немає. AP-снаряди гармат і автогармат залишено.

Реєстраційні ID та мінімальні ресурси для читання старих даних залишено як
невидимі tombstones. Це не доступний контент. Прибрано окреме AP-налаштування
ракет, їхні назви, записи інтеграції Radar і власні записи тегів. Upstream JAR
не змінювався. Перевірка використовувала копію наявного світу; повну міграцію
всіх можливих старих конфігурацій launcher/contraption вручну не перевірено.

## G. Серіалізація та варіанти

Наявна система зберігає повний стек між предметом, розміщенням і пусковою.
Кластерний projectile додатково записує обраний заряд у `ClusterPayload`.
Підривачі, кількість зарядів, паливо й наявні параметри польоту передаються
через існуючу фабрику. Нові великі ракети явно класифіковано як Large.
Guidance, Traverse та адаптивну модель польоту не перепроєктовано.

## H. Описи та Ponder

Додано українські й англійські назви, описи, числові підказки HIT, моделі
предметів і спільну Ponder-сцену для чотирьох ракет, їхніх варіантів та
боєголовки. Мала димова має корпус малої ракети й UV димового снаряда;
HIT — середній корпус і матеріали боєголовки; великі Cluster/FLAK/HE/HEAT —
великий корпус та текстури відповідного великого снаряда. Виправлено батьківські
моделі всіх нових паливних/зарядних варіантів. Моделі використовують наявні ресурси; окремої нової текстурної
серії немає. Оновлено README, CHANGELOG і теги точної синхронізації руху.

## I. Виконана перевірка

| Перевірка | Результат / доказ |
|---|---|
| Dedicated server без Sable/Radar | 447 перевірок після уточнень, `build/payload-base-checks.log` |
| Dedicated server із Sable/Radar | 451 перевірка, `build/payload-radars-checks.log` |
| Запуск клієнта із Sable/Radar | Головне меню, порівняння моделей, `PAYLOAD_CLIENT_STARTUP_PASS`, `PAYLOAD_MODEL_SNAPSHOT_SAVED`, штатне закриття; `build/payload-client-checks.log` |
| Релізна збірка | `BUILD SUCCESSFUL`; `build/payload-release-build.log` |

Знімок із запущеного клієнта: `build/payload-validation-client/screenshots/payload-models.png`.
На ньому зіставлено базові ракети, обидва варіанти та вихідний боєприпас:
Small Smoke, Medium HIT, Large Cluster, Large FLAK, Large HE та Large HEAT.
Перегляд підтвердив правильні корпуси, відповідні текстури зарядів і відсутність
рожево-чорних відсутніх текстур у цих моделях.

Артефакт: `build/libs/cbcatfix-1.1.0.jar`. SHA-256:
`0cb2ac394114200f4ece3b29cfc59780569d701974598c163abed20ec3b72b51`.
Перевірено, що JAR містить оновлені моделі та ефекти, але не містить класів
`com.cbcatfix.audit`.

Перевірено точний крафт HIT і результат x1; завантаження та виконання всіх 12
рецептів ракет; кількість зарядів; відхилення змішаних кластерних типів;
збереження двох різних комплектів підривачів одного типу заряду; фабрики й
серіалізацію всіх 12 ракет, включно з розміщеним сховищем; фактичний випуск
8/16 суббоєприпасів для кожного з чотирьох кластерних типів.

HIT: шкода, відкидування, захист від повторної детонації, вогнестійкість без
втрати імпульсу, захист суцільною стіною, відсутність теплової дії під водою,
збереження стороннього горіння сутності, заборона руйнування через CBC,
вигорання вовни без дропу, NBT round trip, припинення вигорання на тіку 30 та
видалення ефекту на тіку 50. Частину граничних сценаріїв виконано з явним
просуванням часу копії світу; основний цикл ефекту також перевірено на
звичайних серверних тіках.

Sable: фактична зміна швидкості переміщення й ненульова кутова швидкість після
удару поза центром; вигорання вовни на рухомому кораблі. AP: порожні старі
стеки, читання старого NBT, видалення старого розміщеного блока, відхилення
AP-projectile, збереження AP-боєприпасів автогармати та побудова творчих вкладок.

Це цільові перевірки на запущеному Minecraft-сервері, а не JUnit: стандартна
Gradle-задача `test` не має тестових джерел. Інструкції повторення —
`dev/payload-checks/README.md`; діагностика підключається окремим init script.
Звичайна збірка виконується без нього. Додатково перевірено JSON ресурсів,
`git diff --check` та відсутність діагностичних класів у релізному JAR.

## J. Межі перевірки

Не підтверджено ручним ігровим проходженням: усі типи підривачів у всіх
пускових, вигляд HIT/Ponder, баланс на різних кораблях, порівняльну залежність
переміщення від маси та кута, розбирання корабля під час горіння, стрес-тест
багатьох вибухів, повний multiplayer і цикл перезапуску сервера посеред HIT.
NBT round trip не прирівнюється до повного перезапуску сервера.

Після уточнень додано перевірки меж малого підпалу, широкого руйнування скла
й деревини, збереження каменю та блоків за радіусом, відсутності дропу
контейнера, фактичної швидкості/кута кластерів і виживання після старого
50-тікового ліміту. Значення порога руйнування 3 та підпалу 5/8 — стартові
налаштування для ігрового балансування.

Оновлення Radar не входило в цю задачу: використано поточний runtime 5.0.1
та compile API EA-3.1.4. Під час перевірок лишаються окремі upstream-проблеми
рецептів jammer/RWR Radar 5.0.1 та попередження ресурсів CBCAT. Перенесення
на наданий користувачем Radar 5.0.2 тут не виконувалося.

Зміни не закомічено й не опубліковано. Попередні сторонні зміни робочої гілки
збережено. Початкові параметри HIT потребують ігрового балансування.

## Файли реалізації

Наведені файли містять зміни цього етапу. Деякі вже мали попередні незакомічені
зміни, тому весь їхній diff не приписується цій задачі. Попередні зміни
залежностей і конфігурації збірки до переліку не включено. Сам звіт також
додано в `docs/rocket-payload-implementation-20261028.uk.md`.

- `CHANGELOG.md`
- `README.md`
- `dev/payload-checks/README.md`
- `dev/payload-checks/init.gradle`
- `dev/payload-checks/java/com/cbcatfix/audit/HitBoundaryChecks.java`
- `dev/payload-checks/java/com/cbcatfix/audit/PayloadChecks.java`
- `dev/payload-checks/java/com/cbcatfix/audit/PayloadClientChecks.java`
- `dev/payload-checks/java/com/cbcatfix/audit/PayloadShipChecks.java`
- `docs/rocket-payload-implementation-20261028.uk.md`
- `docs/rocket-stage-1-decisions-20261028.uk.md`
- `src/main/java/com/cbcatfix/CbcatFix.java`
- `src/main/java/com/cbcatfix/balance/BalanceDefaults.java`
- `src/main/java/com/cbcatfix/client/AmmunitionDescriptions.java`
- `src/main/java/com/cbcatfix/client/ClientSetup.java`
- `src/main/java/com/cbcatfix/client/ponder/LauncherPonderPlugin.java`
- `src/main/java/com/cbcatfix/client/ponder/RocketPayloadScenes.java`
- `src/main/java/com/cbcatfix/compat/radars/RadarSeekerCompat.java`
- `src/main/java/com/cbcatfix/config/CbcatFixConfig.java`
- `src/main/java/com/cbcatfix/mixin/FuzedClusterProjectileMixin.java`
- `src/main/java/com/cbcatfix/mixin/RemovedApCreativeMixin.java`
- `src/main/java/com/cbcatfix/mixin/RemovedApNeoForgeCreativeMixin.java`
- `src/main/java/com/cbcatfix/mixin/RemovedApRocketStackMixin.java`
- `src/main/java/com/cbcatfix/mixin/RocketDetonationGuardMixin.java`
- `src/main/java/com/cbcatfix/mixin/RocketItemTooltipMixin.java`
- `src/main/java/com/cbcatfix/mixin/RocketMechanicalCraftingMixin.java`
- `src/main/java/com/cbcatfix/munitions/BigClusterRocketItem.java`
- `src/main/java/com/cbcatfix/munitions/BigClusterRocketProjectile.java`
- `src/main/java/com/cbcatfix/munitions/BigFlakRocketItem.java`
- `src/main/java/com/cbcatfix/munitions/BigFlakRocketProjectile.java`
- `src/main/java/com/cbcatfix/munitions/CbcatFixMunitions.java`
- `src/main/java/com/cbcatfix/munitions/ClusterEffect.java`
- `src/main/java/com/cbcatfix/munitions/ClusterPayload.java`
- `src/main/java/com/cbcatfix/munitions/FlakEffect.java`
- `src/main/java/com/cbcatfix/munitions/FlakShellProjectile.java`
- `src/main/java/com/cbcatfix/munitions/HitBlockRemoval.java`
- `src/main/java/com/cbcatfix/munitions/HitBurnEntity.java`
- `src/main/java/com/cbcatfix/munitions/HitEffect.java`
- `src/main/java/com/cbcatfix/munitions/HitProfile.java`
- `src/main/java/com/cbcatfix/munitions/HitSable.java`
- `src/main/java/com/cbcatfix/munitions/MediumHitRocketItem.java`
- `src/main/java/com/cbcatfix/munitions/MediumHitRocketProjectile.java`
- `src/main/java/com/cbcatfix/munitions/SmallSmokeRocketItem.java`
- `src/main/java/com/cbcatfix/munitions/SmallSmokeRocketProjectile.java`
- `src/main/java/com/cbcatfix/rocket/RemovedApRockets.java`
- `src/main/java/com/cbcatfix/rocket/RemovedRocketStack.java`
- `src/main/java/com/cbcatfix/rocket/RocketBalance.java`
- `src/main/java/com/cbcatfix/rocket/RocketBallistics.java`
- `src/main/java/com/cbcatfix/rocket/RocketBlockEntity.java`
- `src/main/java/com/cbcatfix/rocket/RocketBlockProjectile.java`
- `src/main/resources/assets/cbcatfix/lang/en_us.json`
- `src/main/resources/assets/cbcatfix/lang/uk_ua.json`
- `src/main/resources/assets/cbcatfix/models/item/big_cluster_rocket.json`
- `src/main/resources/assets/cbcatfix/models/item/big_cluster_rocket_double_fuel.json`
- `src/main/resources/assets/cbcatfix/models/item/big_cluster_rocket_double_payload.json`
- `src/main/resources/assets/cbcatfix/models/item/big_flak_rocket.json`
- `src/main/resources/assets/cbcatfix/models/item/big_flak_rocket_double_fuel.json`
- `src/main/resources/assets/cbcatfix/models/item/big_flak_rocket_double_payload.json`
- `src/main/resources/assets/cbcatfix/models/item/big_he_rocket.json`
- `src/main/resources/assets/cbcatfix/models/item/big_heat_rocket.json`
- `src/main/resources/assets/cbcatfix/models/item/hit_warhead.json`
- `src/main/resources/assets/cbcatfix/models/item/medium_hit_rocket.json`
- `src/main/resources/assets/cbcatfix/models/item/medium_hit_rocket_double_fuel.json`
- `src/main/resources/assets/cbcatfix/models/item/medium_hit_rocket_double_payload.json`
- `src/main/resources/assets/cbcatfix/models/item/small_smoke_rocket.json`
- `src/main/resources/assets/cbcatfix/models/item/small_smoke_rocket_double_fuel.json`
- `src/main/resources/assets/cbcatfix/models/item/small_smoke_rocket_double_payload.json`
- `src/main/resources/assets/cbcatfix/particles/hit_flame.json`
- `src/main/resources/cbcatfix.mixins.json`
- `src/main/resources/data/cbcatfix/recipe/hit_warhead.json`
- `src/main/resources/data/cbcatfix/recipe/mechanical_crafting/rockets/ap_rocket_item_double_payload.json`
- `src/main/resources/data/cbcatfix/recipe/mechanical_crafting/rockets/ap_rocket_item_lightweight.json`
- `src/main/resources/data/cbcatfix/recipe/mechanical_crafting/rockets/ap_rocket_item_long_range.json`
- `src/main/resources/data/cbcatfix/recipe/mechanical_crafting/rockets/big_ap_rocket_double_payload.json`
- `src/main/resources/data/cbcatfix/recipe/mechanical_crafting/rockets/big_ap_rocket_lightweight.json`
- `src/main/resources/data/cbcatfix/recipe/mechanical_crafting/rockets/big_ap_rocket_long_range.json`
- `src/main/resources/data/cbcatfix/recipe/mechanical_crafting/rockets/big_cluster_rocket_double_payload.json`
- `src/main/resources/data/cbcatfix/recipe/mechanical_crafting/rockets/big_cluster_rocket_lightweight.json`
- `src/main/resources/data/cbcatfix/recipe/mechanical_crafting/rockets/big_cluster_rocket_long_range.json`
- `src/main/resources/data/cbcatfix/recipe/mechanical_crafting/rockets/big_flak_rocket_double_payload.json`
- `src/main/resources/data/cbcatfix/recipe/mechanical_crafting/rockets/big_flak_rocket_lightweight.json`
- `src/main/resources/data/cbcatfix/recipe/mechanical_crafting/rockets/big_flak_rocket_long_range.json`
- `src/main/resources/data/cbcatfix/recipe/mechanical_crafting/rockets/medium_ap_rocket_item_double_payload.json`
- `src/main/resources/data/cbcatfix/recipe/mechanical_crafting/rockets/medium_ap_rocket_item_lightweight.json`
- `src/main/resources/data/cbcatfix/recipe/mechanical_crafting/rockets/medium_ap_rocket_item_long_range.json`
- `src/main/resources/data/cbcatfix/recipe/mechanical_crafting/rockets/medium_hit_rocket_double_payload.json`
- `src/main/resources/data/cbcatfix/recipe/mechanical_crafting/rockets/medium_hit_rocket_lightweight.json`
- `src/main/resources/data/cbcatfix/recipe/mechanical_crafting/rockets/medium_hit_rocket_long_range.json`
- `src/main/resources/data/cbcatfix/recipe/mechanical_crafting/rockets/small_smoke_rocket_double_payload.json`
- `src/main/resources/data/cbcatfix/recipe/mechanical_crafting/rockets/small_smoke_rocket_lightweight.json`
- `src/main/resources/data/cbcatfix/recipe/mechanical_crafting/rockets/small_smoke_rocket_long_range.json`
- `src/main/resources/data/createbigcannons/tags/item/autocannon_rounds.json`
- `src/main/resources/data/ritchiesprojectilelib/tags/entity_type/precise_motion.json`
