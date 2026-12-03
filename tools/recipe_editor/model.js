(() => {
    "use strict";
    const catalog = window.RECIPE_EDITOR_CATALOG ?? {items: [], recipes: [], maxWidth: 9, maxHeight: 9};
    const items = new Map(catalog.items.map((item, index) => [item.id, {...item, index}]));
    const tags = new Map();
    for (const item of items.values()) {
        for (const tag of item.tags) {
            if (!tags.has(tag)) tags.set(tag, []);
            tags.get(tag).push(item);
        }
    }
    const mods = {minecraft: "Minecraft", create: "Create", createbigcannons: "Create Big Cannons",
        cbc_at: "CBC: Advanced Technologies", cbcatfix: "CBCAT Fix"};
    const types = {
        "minecraft:crafting_shaped": ["Верстак · форма", "Верстак", "grid"],
        "minecraft:crafting_shapeless": ["Верстак · без форми", "Верстак", "inputs", 9],
        "create:mechanical_crafting": ["Mechanical Crafting", "Mechanical Crafter", "grid"],
        "create:mixing": ["Mixing", "Mechanical Mixer + Basin", "inputs", 64],
        "create:compacting": ["Packing", "Mechanical Press + Basin", "inputs", 64],
        "create:pressing": ["Pressing", "Mechanical Press + Depot / Belt", "inputs", 1],
        "create:deploying": ["Item Application", "Deployer", "inputs", 2],
        "create:milling": ["Milling", "Millstone", "inputs", 1],
        "create:crushing": ["Crushing", "Crushing Wheels", "inputs", 1],
        "create:sequenced_assembly": ["Sequenced Assembly", "Конвеєр та машини за етапами", "sequence", 1],
        "cbc_at:rocket_fuzing": ["Rocket Fuzing", "Верстак", "reference"]
    };
    const groups = {Small: "Малі ракети", Medium: "Середні ракети", Large: "Великі ракети",
        Components: "Компоненти", Fuel: "Тверде паливо", Equipment: "Обладнання", Other: "Інше"};
    const stages = {
        "create:deploying": "Deployer",
        "create:pressing": "Mechanical Press",
        "create:cutting": "Mechanical Saw",
        "create:filling": "Spout"
    };
    const status = {Original: "Чинний", Draft: "Чернетка", Approved: "Погоджено", Implemented: "Впроваджено"};
    const isInteger = (value, min, max) => Number.isInteger(value) && value >= min && value <= max;
    const idFormat = /^[a-z0-9_.-]+:[a-z0-9_./-]+$/;
    const clone = value => structuredClone(value);
    const describe = type => types[type] ?? [type || "Тип рецепта", "Спеціальний обробник", "reference"];
    const refName = ref => ref.item ? (items.get(ref.item)?.name ?? ref.item) : ref.tag ? "#" + ref.tag : ref.fluid ?? ref.raw?.type ?? "Спеціальний вхід";
    const refId = ref => ref.item ?? (ref.tag && "#" + ref.tag) ?? ref.fluid ?? JSON.stringify(ref.raw);
    const namespace = id => id?.split(":")[0] ?? "";
    const blank = (id = "cbcatfix:recipe_draft") => ({
        uid: crypto.randomUUID(), id, sourceId: null, group: "Other", status: "Draft",
        type: "create:mechanical_crafting", width: 3, height: 3, cells: Array(9).fill(null),
        output: {id: "", count: 1}, configuration: null, notes: "", options: {}
    });

    function references(ingredient) {
        if (!ingredient) return [];
        return (Array.isArray(ingredient) ? ingredient : [ingredient]).map(value => {
            if (typeof value === "string") return value.startsWith("#") ? {tag: value.slice(1)} : {item: value};
            if (value.fluid) return {fluid: value.fluid, amount: value.amount, raw: value};
            if (value.type) return {raw: value};
            if (value.item) return {item: value.item};
            if (value.tag) return {tag: value.tag};
            return {raw: value};
        });
    }

    function ingredientCell(ingredient) {
        const refs = references(ingredient);
        return refs.length ? {mode: "required", alternatives: refs} : null;
    }

    function compartment(recipe) {
        const config = recipe.configuration;
        if (!config) return null;
        const anchor = item => recipe.cells.flatMap((cell, index) => cell?.mode === "required"
            && cell.alternatives.length === 1 && cell.alternatives[0].item === item ? [index] : []);
        const fuel = anchor(config.fuel);
        const charge = anchor(config.charge);
        if (fuel.length !== 1 || charge.length !== 1) return null;
        const left = Math.min(fuel[0] % recipe.width, charge[0] % recipe.width);
        const right = Math.max(fuel[0] % recipe.width, charge[0] % recipe.width);
        const top = Math.min(Math.floor(fuel[0] / recipe.width), Math.floor(charge[0] / recipe.width));
        const bottom = Math.max(Math.floor(fuel[0] / recipe.width), Math.floor(charge[0] / recipe.width));
        const interior = new Set();
        for (let y = top; y <= bottom; y++) {
            for (let x = left; x <= right; x++) interior.add(y * recipe.width + x);
        }
        return {fuel: fuel[0], charge: charge[0], interior};
    }

    function fromOriginal(entry) {
        const source = entry.recipe;
        const draft = {...blank(entry.id), uid: entry.id, sourceId: entry.id, group: entry.group,
            status: "Original", type: source.type, configuration: entry.configuration ?? null};
        const result = clone(source.result ?? source.results?.[0] ?? {});
        draft.output = {...result, id: result.id ?? "", count: result.count ?? 1};
        const {type, pattern, key, ingredient, ingredients, result: shapedResult, results, loops,
            transitional_item: transitional, sequence, ...options} = source;
        draft.options = options;
        draft.secondaryOutputs = clone(results?.slice(1) ?? []);
        if (pattern) {
            draft.width = pattern[0].length;
            draft.height = pattern.length;
            draft.cells = Array.from(pattern.join(""), letter => ingredientCell(key[letter]));
        } else {
            const inputs = ingredients ?? (ingredient ? [ingredient] : []);
            draft.width = Math.max(1, inputs.length);
            draft.height = 1;
            draft.cells = inputs.length ? inputs.map(ingredientCell) : [null];
        }
        if (sequence) {
            draft.sequence = {loops, transitional: transitional.id, steps: sequence.map(step => ({
                type: step.type, added: references((step.ingredients ?? [])[1]),
                raw: clone(step)
            }))};
        }
        if (draft.configuration) {
            const area = compartment(draft);
            if (area) for (const index of area.interior) if (!draft.cells[index]) {
                draft.cells[index] = {mode: "optional", alternatives: [{item: draft.configuration.fuel}, {item: draft.configuration.charge}]};
            }
        }
        return draft;
    }

    function dimensions(recipe) {
        if (recipe.type === "minecraft:crafting_shaped") return [3, 3];
        const [, , layout, max] = describe(recipe.type);
        return layout === "grid" ? [catalog.maxWidth, catalog.maxHeight] : [max ?? 1, 1];
    }

    function resize(recipe, width, height) {
        const cells = Array.from({length: width * height}, (_, index) => {
            const x = index % width;
            const y = Math.floor(index / width);
            return x < recipe.width && y < recipe.height ? recipe.cells[y * recipe.width + x] : null;
        });
        return {...recipe, width, height, cells};
    }

    function validate(recipe) {
        const rows = [];
        const error = message => rows.push({level: "error", message});
        const note = message => rows.push({level: "note", message});
        if (!idFormat.test(recipe.id)) error("Вкажи ID рецепта у форматі modid:шлях.");
        const mode = describe(recipe.type)[2];
        if (mode === "reference") {
            error("Цей спеціальний обробник доступний як довідка. Його правила задано в Java.");
            return rows;
        }
        const [maxWidth, maxHeight] = dimensions(recipe);
        if (!isInteger(recipe.width, 1, maxWidth) || !isInteger(recipe.height, 1, maxHeight)) {
            error("Розміри виходять за межі цього типу рецепта.");
        }
        const output = items.get(recipe.output.id);
        if (!output) error("Вибери зареєстрований предмет результату.");
        else if (!isInteger(recipe.output.count, 1, output.maxStack)) error("Кількість результату перевищує розмір стека або є недійсною.");
        if (!recipe.cells.some(cell => cell?.mode === "required")) error("Потрібен хоча б один обов’язковий інгредієнт.");
        const validateRef = (ref, label) => {
            if (ref.item && !items.has(ref.item)) error(label + " — відсутній предмет " + ref.item);
            if (ref.tag && !tags.has(ref.tag)) error(label + " — відсутній або порожній тег #" + ref.tag);
            if (!ref.item && !ref.tag) error(label + " — вхід зі спеціальним форматом потребує ручної інтеграції.");
        };
        for (const [index, cell] of recipe.cells.entries()) {
            if (!cell) continue;
            const label = "Комірка " + (index % recipe.width + 1) + "×" + (Math.floor(index / recipe.width) + 1);
            if (!cell.alternatives.length) error(label + " — вибери хоча б один інгредієнт.");
            cell.alternatives.forEach(ref => validateRef(ref, label));
        }
        if (recipe.type === "create:deploying" && (recipe.width !== 2 || recipe.cells.some(cell => cell?.mode !== "required"))) {
            error("Deployer потребує двох обов’язкових входів — предмета на депо та предмета в руці.");
        }
        if (mode === "sequence") {
            const sequence = recipe.sequence;
            if (!sequence || !items.has(sequence.transitional) || !isInteger(sequence.loops, 1, 2147483647) || !sequence.steps.length) {
                error("Для Sequenced Assembly потрібні вихідний інгредієнт, проміжний предмет, етапи й додатне число циклів.");
            }
            for (const [index, step] of (sequence?.steps ?? []).entries()) {
                if (!["create:deploying", "create:pressing", "create:cutting"].includes(step.type)) {
                    error("Етап " + (index + 1) + " потребує ручної інтеграції. Редактор підтримує Deployer, Press і Saw з предметами.");
                }
                if (step.type === "create:deploying" && !step.added.length) error("Додай предмет у руку Deployer на етапі " + (index + 1) + ".");
                step.added.forEach(ref => validateRef(ref, "Етап " + (index + 1)));
            }
        }
        if (!recipe.configuration && recipe.cells.some(cell => cell?.mode === "optional")) {
            error("Цей серіалізатор не підтримує необов’язкові входи. Наявні такі входи працюють лише в ракетному складанні CBCAT Fix.");
        }
        const config = recipe.configuration;
        if (!config) {
            if (configuredOriginal(recipe.output.id)) error("Для цього результату потрібні правила й компоненти чинної ракети.");
            return rows;
        }
        if (recipe.type !== "create:mechanical_crafting") error("Конфігурована ракета потребує Mechanical Crafting.");
        const original = configuredOriginal(recipe.output.id);
        const components = recipe.output.components;
        if (!original || JSON.stringify(config) !== JSON.stringify(original.configuration)
            || !components || components["cbcatfix:propellant_count"] !== config.minPropellant
            || components["createbigcannons:projectile"]?.[0]?.item?.id !== config.charge) {
            error("Чинна архітектура прив’язує клас, тип заряду та місткість до конкретної ракети.");
        }
        const area = compartment(recipe);
        if (!area) {
            error("Відсік потребує рівно одного обов’язкового палива й одного обов’язкового заряду в різних комірках.");
            return rows;
        }
        let optional = 0;
        for (const [index, cell] of recipe.cells.entries()) {
            if (index === area.fuel || index === area.charge) continue;
            if (!area.interior.has(index) && cell?.mode !== "optional") continue;
            if (!area.interior.has(index) || cell?.mode !== "optional" ||
                cell.alternatives.length !== 2 ||
                ![config.fuel, config.charge].every(id => cell.alternatives.some(ref => ref.item === id))) {
                error("Комірки між паливом і зарядом мають приймати обидва інгредієнти. Необов’язкові входи зовні відсіку потребують нового обробника.");
                return rows;
            }
            optional++;
        }
        if (optional + 2 < config.capacity) error("Відсік замалий для спільної місткості " + config.capacity + ".");
        if (optional + 2 > config.capacity) note("Нейтральних комірок більше, ніж можна заповнити за лімітом " + config.capacity + ".");
        return rows;
    }

    function readProject(text) {
        const project = JSON.parse(text);
        if (project?.format !== "cbcatfix_recipe_designs" || project.version !== 1 || !Array.isArray(project.recipes)) {
            throw new Error("Очікується rocket_recipe_designs.json версії 1.");
        }
        const seen = new Set();
        const validRef = ref => ref && typeof ref === "object" &&
            (typeof ref.item === "string" || typeof ref.tag === "string" || typeof ref.fluid === "string" || ref.raw);
        for (const recipe of project.recipes) {
            if (!recipe || typeof recipe.uid !== "string" || seen.has(recipe.uid) || typeof recipe.id !== "string" ||
                typeof recipe.notes !== "string" || !Object.hasOwn(types, recipe.type) || !Object.hasOwn(groups, recipe.group) ||
                !Object.hasOwn(status, recipe.status) || !isInteger(recipe.width, 1, 64) || !isInteger(recipe.height, 1, 9) ||
                !Array.isArray(recipe.cells) || recipe.cells.length !== recipe.width * recipe.height ||
                !recipe.output || typeof recipe.output.id !== "string" || !Number.isInteger(recipe.output.count) ||
                recipe.cells.some(cell => cell !== null && (!["required", "optional"].includes(cell.mode)
                    || !Array.isArray(cell.alternatives) || !cell.alternatives.every(validRef))) ||
                (recipe.sequence && (!Array.isArray(recipe.sequence.steps) || recipe.sequence.steps.some(
                    step => !step || !Object.hasOwn(stages, step.type) || !Array.isArray(step.added) || !step.added.every(validRef)))) ||
                (recipe.configuration && (recipe.configuration.mode !== "cbcatfix:rocket_compartment" ||
                    typeof recipe.configuration.fuel !== "string" || typeof recipe.configuration.charge !== "string" ||
                    !isInteger(recipe.configuration.capacity, 1, 81)))) {
                throw new Error("Пошкоджена структура рецепта в імпорті.");
            }
            seen.add(recipe.uid);
        }
        return project;
    }

    const sources = new Map(catalog.recipes.map(entry => [entry.id, entry]));
    const originals = new Map(catalog.recipes.map(entry => [entry.id, fromOriginal(entry)]));
    const configuredOriginal = item => [...originals.values()].find(recipe => recipe.configuration && recipe.output.id === item);
    window.RecipeEditorModel = {catalog, items, tags, mods, types, groups, stages, status, clone, blank, describe,
        refName, refId, namespace, compartment, dimensions, resize, validate, readProject, sources, originals, configuredOriginal};
})();
