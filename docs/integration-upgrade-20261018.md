# Оновлення інтеграцій — 18.10.2026

## Вибрані залежності

- Create Aeronautics bundle 1.3.2: Aeronautics, Simulated та Offroad 1.3.2.
- Radars `5.0-EA-3.1.4-1.21.1`: наданий користувачем JAR.
- Arcon `1.05-prerelease-2.4`: наданий користувачем JAR.
- Java 21, Minecraft 1.21.1, Create 6.0.10,
  CBC 5.11.7, CBCAT 0.1.4c, Sable 2.0.6 залишаються базою.
- Після початкової перевірки на NeoForge 21.1.228 окремо оновлено
  середовище розробки до NeoForge 21.1.262 та ModDevGradle 2.0.148.
- JEI 19.27.0.340 та Jade 15.10.6 залишаються вибраними.

Профілі `base`, `radars`, `arcon`, `full` розділяють додаткові залежності.
Звичайний запуск вибирає `full`. `minimalRuntime` зберігає значення `base`.
Kaboom 1.0.0-EA не входить до жодного профілю: його старий WeaponShotContext
несумісний із Radars 3.1.x. Історичний хеш лишається в маніфесті.

`verifyLocalDependencies` перевіряє SHA-512 локальних compile-залежностей і
вибраних runtime-компонентів перед compileJava. JAR не додаються до Git.
Це перевірка локальних артефактів, не повне блокування транзитивного Maven-графа.

## Перевірка JEI: виправлення попереднього висновку аудиту

Позначка Modrinth «Minecraft 1.21.1» недостатня для висновку про сумісність.
Внутрішні metadata офіційних JAR 19.64.0.455, 19.51.0.418 та 19.50.0.414
декларують `minecraft [1.21, 1.21.1)` і `neoforge [21.1.238,)`.
Перший діапазон виключає 1.21.1, другий перевищує поточну базу.
Тому вони не активовані. Metadata сторонніх JAR не переписувалися.
19.64.0.455 також потребує `mezz_config [0.6.3,1.0.0)`.

Джерела:
- https://modrinth.com/mod/jei/version/iv3KiVkE
- https://modrinth.com/mod/jei/version/ufHUqt9b
- https://modrinth.com/mod/jei/version/zKog3N6a
- https://modrinth.com/mod/create-aeronautics/version/44pLdPGg

Gradle 8.9 залишено; збірка з ModDevGradle 2.0.148 та NeoForge 21.1.262
успішна. Перехід на Gradle 9 не потрібен для встановлених модів і не
підтверджений цими перевірками. Мінімальна версія NeoForge в metadata
залишається 21.1.228: початкова матриця підтвердила роботу й на ній.

## Radars та Arcon

У Radars 3.1.4 усі 101 класи api/ побайтово ідентичні 3.1.3. Збережені
точки перехоплення Traverse і DIRECT; чинні адаптери не видалялися.
Зміни внутрішнього WeaponNetworkRuntime потребують окремих ігрових перевірок
перепідключення, кількох контролерів та рухомих установок.

Arcon вимагає Simulated >=1.3.1; оновлення до 1.3.2 виконує цю вимогу.
Його mixins впливають на CBC clipAndDamage, ProjectileBurst,
FuzedBigCannonProjectile та CustomExplosion. Успішний запуск не доводить
коректність усіх комбінацій броні, ERA та суббоєприпасів.

Публічний Arcon ThermalSources.update/remove придатний для майбутнього
optional-адаптера тепла. Його не підключено до ракет: тепловиділення, радіус,
час дії та наслідки для балансу ще не визначені.

## Автоматична перевірка

`dev/check-integrations.ps1` запускає dedicated-server аудит послідовно для
чотирьох профілів. Потрібні server.properties та level.dat наявного світу.
Сценарій не створює новий світ і перевіряє завершальні маркери, а не лише
код повернення Gradle. Для radars/full перевіряє також контракти ГСН.

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File dev/check-integrations.ps1 -ServerDirectory build/architecture-server-minimal -Offline
```

ExecutionPolicy змінюється лише для цього процесу. Перед звичайним запуском
слід використовувати наявний резервований світ перевірки: сервер зберігає його.

Повний набір Radars + Arcon пройшов 2964 серверні assertions, перевірки
збереження ГСН та radar observation. Логи: build/integration-full-20261018.log
і build/integration-checks/. Клієнт завантажив наявний світ Architecture:
перевірено моделі, tooltip, 12 варіантів кластера, 53 описи боєприпасів,
7 завантажених патронів і повне відтворення Ponder. Лог:
build/integration-client-20261018.log.

Клієнтську перевірку повторено на NeoForge 21.1.262 і ModDevGradle 2.0.148:
build/integration-client-new-loader-20261018.log. Світ Architecture відкрився,
перевірки моделей/tooltip і повне відтворення Ponder завершилися успішно.
Серверну матрицю повторено тим самим сценарієм: base та arcon пройшли
по 2913 assertions, radars та full — по 2964, включно з перевірками ГСН.
Усі чотири профілі завершилися успішно. Актуальні логи зберігаються
у build/integration-checks/.

## Відомі повідомлення та межі перевірки

- Radars має два помилкові рецепти: radar_jammer і radar_warning_reciever.
- Arcon за відсутності необов'язкових модів виводить попередження про їх класи.
- У повному клієнтському наборі JEI повідомляє про порожні item stacks у
  creative tab. Власника цієї вкладки за поточним повідомленням не встановлено.
- Живий бій HE/AP/HEAT/кластерів проти Arcon ERA, рухомі установки,
  перепідключення мережі, chaff/RWR та звуки в multiplayer потребують окремого
  сценарію. Не позначені як перевірені.
- CBC Realistic Ballistics відсутній; раніше знайдений конфлікт Redirect
  з ним цим оновленням не виправлений.
- На новій NeoForge компілятор попереджає про deprecated EventBusSubscriber.bus.
  Аннотацію збережено для підтримки попередньої мінімальної версії завантажувача.
