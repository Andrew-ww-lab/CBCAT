# Create Radiologistics 1.1.4 — перевірка від 2026-10-19

Перевірено наданий користувачем JAR. Його SHA-512 записано в
`libs/dependencies.json`. Додано до `libs/` і runtime-профілю `full`;
це необов'язковий тестовий мод, не залежність опублікованого CBCAT Fix.

## Межі сумісності

- Metadata: Minecraft `[1.21.1,1.22)`, NeoForge `[21.1.206,)`, Create `[0.6,)`.
  Наші 1.21.1 / 21.1.262 / 6.0.10 входять у діапазони, але широкий діапазон
  Create сам по собі не доводить API-сумісність.
- `RadiologisticsMixinPlugin` перевіряє присутність Radars, Simulated і Vista
  перед відповідними mixin-ами; `ClientConfigsMixin` оголошений клієнтським.
- `WeaponFiringControlMixin` додає `HEAD`/`RETURN` у `tick`: тимчасово задає
  `binoMode` і `binoTargetPos` для `custom_target*`. Наш
  `RadarDirectLauncherAimMixin` обгортає `CannonUtil.isPoweredRocket` усередині
  `tick` та `DirectCbcMountMotion.estimateTicks` в іншому методі.
  Прямого конфлікту ін'єкцій у перевіреному запуску не виявлено.
- Фікс Kaboom змінює окремий `RocketPodWeaponShotAdapter`, тому не конкурує
  з цими ін'єкціями. Його регресійні перевірки з Radiologistics пройдено.

## Що не можна вважати повною інтеграцією

1. `RadarIntegration.setCustomTarget` створює трек `MISC`, записує внутрішні
   `currenttrack`, `activeTrackCache`, `cachedTracks`, `selectedWasAuto` та
   `Group.selectedTargetId`. Це залежність від внутрішніх полів Radars,
   яку потрібно повторно перевіряти після його оновлення.
2. Наш `RadarDesignation.captureNetwork` читає `RadarNetworkApi.getSelectedContact`
   і перевіряє метадані контакту. Саме наведення установки через bino mode
   не доводить, що координатна ціль доступна ГСН ракети. Потрібен сценарій
   «задати координати → отримати контакт API → запустити → втратити/змінити
   ціль». Не слід обходити серверну перевірку цілі або повертати наведення
   до стану підривника. Якщо контакт не передається, доречний адаптер через
   публічний API Radars, а не ще одна копія його кешів.
3. `CBCIntegrationHelper` визначає звичайні гармати за назвами класів та
   читає їх через reflection. Перевірені гілки огляду боєприпасів призначені
   для big cannon / autocannon; спеціальної підтримки `MountedRocketStorage`
   немає. Для достовірної телеметрії наших ракетних слотів потрібен окремий
   адаптер читання стану, місткості та готовності, без власного інвентарю.
4. Redstone Link, swivel bearings, радіомережі та node-програми потребують
   сценаріїв у грі. Перевірка запуску не є перевіркою всіх цих механік.

## Виконана перевірка

Сервер: повний набір CBCAT Fix + Radars 3.1.4 + Simulated 1.3.2 + Arcon 2.4
+ Kaboom 1.0.0-EA з окремим фіксом + Radiologistics 1.1.4.
Пройдено 2970 assertions, зокрема 6 перевірок Kaboom. Лог:
`build/radiologistics-server.log`. Використано наявний світ, нового не створено.
Клієнт також відкрив наявний світ Architecture, пройшов перевірки моделей,
tooltip та повне відтворення Ponder; `BUILD SUCCESSFUL`.
Лог: `build/radiologistics-client.log`.

Для початку ігрових тестів додатковий патч CBCAT не потрібен. Це висновок
про перевірений запуск і регресії, а не гарантія відсутності всіх конфліктів.
