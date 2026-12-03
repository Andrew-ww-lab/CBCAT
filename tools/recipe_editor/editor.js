(() => {
    "use strict";
    const M = window.RecipeEditorModel;
    const $ = id => document.getElementById(id);
    const storageKey = "cbcatfix.recipe_editor.v1";
    const categories = {block: "Блоки", item: "Предмети", ammunition: "Боєприпаси", equipment: "Обладнання"};
    const pageSize = 60;
    let saves = new Map();
    let favorites = new Set();
    let used = new Map();
    let past = [];
    let future = [];
    let selected = 0;
    let target = "cell";
    let stageIndex = 0;
    let clipboard;
    let dragging = null;
    let page = 0;
    let tab = "all";
    let searchTimer;
    const firstRecipe = [...M.originals.values()].find(recipe => recipe.group === "Small");
    let active = firstRecipe?.uid ?? M.blank().uid;

    function element(tag, className, text) {
        const node = document.createElement(tag);
        if (className) node.className = className;
        if (text !== undefined) node.textContent = text;
        return node;
    }

    function button(label, action, className = "", title = "") {
        const node = element("button", className, label);
        node.type = "button";
        node.title = title;
        node.addEventListener("click", action);
        return node;
    }

    function options(select, entries) {
        select.replaceChildren(...entries.map(([value, label]) => {
            const option = element("option", "", label);
            option.value = value;
            return option;
        }));
    }

    function notice(message) {
        $("notice").hidden = !message;
        $("notice").textContent = message;
    }

    function current() { return saves.get(active) ?? M.originals.get(active); }
    function displayName(recipe) {
        return M.items.get(recipe.output.id)?.name ?? (recipe.type === "cbc_at:rocket_fuzing" ? "Установлення підривника" : recipe.id);
    }

    function project() {
        return {format: "cbcatfix_recipe_designs", version: 1, active,
            recipes: [...saves.values()], favorites: [...favorites], used: [...used]};
    }

    function hydrate(data) {
        saves = new Map(data.recipes.map(recipe => [recipe.uid, recipe]));
        favorites = new Set((Array.isArray(data.favorites) ? data.favorites : []).filter(id => M.items.has(id)));
        used = new Map((Array.isArray(data.used) ? data.used : []).filter(entry =>
            Array.isArray(entry) && M.items.has(entry[0]) && Number.isFinite(entry[1])));
        active = saves.has(data.active) || M.originals.has(data.active) ? data.active
            : saves.keys().next().value ?? firstRecipe?.uid;
        if (!active) {
            const draft = M.blank();
            saves.set(draft.uid, draft);
            active = draft.uid;
        }
        past = [];
        future = [];
        selected = 0;
        target = "cell";
    }

    function save() {
        try {
            localStorage.setItem(storageKey, JSON.stringify(project()));
            $("save-status").textContent = "Збережено локально";
        } catch {
            $("save-status").textContent = "Збереження браузера недоступне · експортуй JSON";
        }
    }

    function write(recipe) {
        if (recipe.status === "Original" && M.originals.has(recipe.uid)) saves.delete(recipe.uid);
        else saves.set(recipe.uid, recipe);
        save();
        render();
    }

    function change(update, keepStatus = false) {
        const prior = current();
        const next = M.clone(prior);
        update(next);
        if (JSON.stringify(next) === JSON.stringify(prior)) return;
        if (!keepStatus) next.status = "Draft";
        past.push(prior);
        future = [];
        write(next);
    }

    function undo() {
        if (!past.length) return;
        future.push(current());
        selected = 0;
        target = "cell";
        write(past.pop());
    }

    function redo() {
        if (!future.length) return;
        past.push(current());
        selected = 0;
        target = "cell";
        write(future.pop());
    }

    function open(uid) {
        active = uid;
        selected = 0;
        target = "cell";
        past = [];
        future = [];
        save();
        render();
    }

    function icon(ref, size = 28) {
        const item = ref?.item ? M.items.get(ref.item) : ref?.tag ? M.tags.get(ref.tag)?.[0] : null;
        if (!item) {
            const label = ref?.tag ? "#" : ref?.fluid ? "≈" : "·";
            return element("span", "icon placeholder", label);
        }
        const {columns, rows, tile, width, height} = M.catalog;
        const offset = item.index % (columns * rows);
        const column = offset % columns;
        const row = Math.floor(offset / columns);
        const atlas = Math.floor(item.index / (columns * rows));
        const scale = size / tile;
        const node = element("span", "icon");
        node.setAttribute("aria-hidden", "true");
        node.style.setProperty("--icon-size", size + "px");
        node.style.backgroundImage = 'url("generated/icons-' + atlas + '.png")';
        node.style.backgroundSize = (width * scale) + "px " + (height * scale) + "px";
        node.style.backgroundPosition = (-column * size) + "px " + (-row * size) + "px";
        return node;
    }

    function describeItem(item) {
        return item.name + "\n" + item.id + "\n" + M.mods[M.namespace(item.id)] +
            (item.tags.length ? "\n" + item.tags.map(tag => "#" + tag).join(", ") : "");
    }

    function renderLibrary() {
        const search = $("recipe-search").value.toLowerCase().trim();
        const all = new Map([...M.originals, ...saves]);
        const groupElements = [];
        for (const [group, label] of Object.entries(M.groups)) {
            const recipes = [...all.values()].filter(recipe => recipe.group === group &&
                (recipe.id + " " + displayName(recipe)).toLowerCase().includes(search));
            if (!recipes.length) continue;
            const container = element("section");
            container.append(element("h3", "recipe-group", label));
            for (const recipe of recipes) {
                const row = button("", () => open(recipe.uid), "recipe-row", recipe.id + "\n" + M.status[recipe.status]);
                row.dataset.status = recipe.status;
                row.dataset.recipe = recipe.uid;
                row.setAttribute("aria-current", String(recipe.uid === active));
                row.append(icon({item: recipe.output.id}, 24), element("span", "", displayName(recipe)), element("span", "status-dot"));
                container.append(row);
            }
            groupElements.push(container);
        }
        $("recipe-list").replaceChildren(...groupElements);
    }

    function configureTarget(next, index = selected) {
        target = next;
        if (next === "cell") selected = index;
        if (next === "stage") stageIndex = index;
        renderRecipe();
        renderCatalog();
    }

    function setCellRef(index, ref, add = false) {
        change(recipe => {
            const cell = recipe.cells[index];
            const refs = add && cell ? [...cell.alternatives] : [];
            if (!refs.some(existing => M.refId(existing) === M.refId(ref))) refs.push(ref);
            recipe.cells[index] = {mode: cell?.mode ?? "required", alternatives: refs};
        });
    }

    function selectIngredient(id) {
        used.set(id, (used.get(id) ?? 0) + 1);
        if (target === "output") {
            change(recipe => {
                const itemChanged = id !== recipe.output.id;
                if (itemChanged && recipe.output.components &&
                    !confirm("Заміна предмета прибере компоненти попереднього результату. Продовжити?")) return;
                recipe.output = itemChanged ? {id, count: recipe.output.count} : recipe.output;
            });
        } else if (target === "transitional") {
            change(recipe => { recipe.sequence.transitional = id; });
        } else if (target === "stage") {
            change(recipe => { recipe.sequence.steps[stageIndex].added = [{item: id}]; });
        } else {
            setCellRef(selected, {item: id});
        }
        save();
    }

    function grid(recipe, interactive) {
        const node = element("div", "grid");
        node.style.setProperty("--width", recipe.width);
        const compartment = M.compartment(recipe);
        for (const [index, cell] of recipe.cells.entries()) {
            const role = index === compartment?.fuel ? "fuel" : index === compartment?.charge ? "charge" : "";
            const details = [role === "fuel" ? "Обов’язкове паливо" : role === "charge" ? "Обов’язковий заряд"
                : cell?.mode === "optional" ? "Нейтральна комірка" : cell ? "Обов’язкова комірка" : "Порожня комірка"];
            details.push(...(cell?.alternatives.map(M.refName) ?? []));
            const position = (index % recipe.width + 1) + "×" + (Math.floor(index / recipe.width) + 1);
            const cellNode = interactive ? button("", () => configureTarget("cell", index), "cell", details.join("\n"))
                : element("div", "cell");
            cellNode.dataset.slot = index;
            cellNode.dataset.mode = cell?.mode ?? "empty";
            cellNode.dataset.role = role;
            const item = cell?.alternatives[0];
            if (cell?.mode === "optional") cellNode.append(element("span", "cell-placeholder", "◇"));
            else if (item) cellNode.append(icon(item, interactive ? 32 : 24));
            if (role || cell?.alternatives.length > 1) {
                cellNode.append(element("span", "cell-badge", role === "fuel" ? "П" : role === "charge" ? "З"
                    : cell.mode === "optional" && recipe.configuration ? "П/З" : "+" + (cell.alternatives.length - 1)));
            }
            if (interactive) {
                cellNode.setAttribute("aria-label", position + " · " + details.join(" · "));
                cellNode.setAttribute("aria-pressed", String(target === "cell" && index === selected));
                cellNode.draggable = Boolean(cell);
                cellNode.addEventListener("contextmenu", event => {
                    event.preventDefault();
                    change(draft => { draft.cells[index] = null; });
                });
                cellNode.addEventListener("dragstart", event => {
                    dragging = {slot: index, copy: event.ctrlKey};
                    event.dataTransfer.setData("text/plain", "cell:" + index);
                    event.dataTransfer.effectAllowed = "copyMove";
                });
                cellNode.addEventListener("dragend", () => { dragging = null; });
                dropZone(cellNode, event => {
                    const data = event.dataTransfer.getData("text/plain");
                    if (data.startsWith("item:") && M.items.has(data.slice(5))) {
                        selected = index;
                        target = "cell";
                        selectIngredient(data.slice(5));
                    } else if (dragging?.slot !== undefined && dragging.slot !== index) {
                        const from = dragging.slot;
                        const copy = dragging.copy || event.ctrlKey;
                        change(draft => {
                            const displaced = draft.cells[index];
                            draft.cells[index] = M.clone(draft.cells[from]);
                            if (!copy) draft.cells[from] = displaced;
                        });
                    }
                    dragging = null;
                });
            }
            node.append(cellNode);
        }
        return node;
    }

    function dropZone(node, onDrop) {
        node.addEventListener("dragover", event => {
            event.preventDefault();
            node.classList.add("drag-target");
        });
        node.addEventListener("dragleave", () => node.classList.remove("drag-target"));
        node.addEventListener("drop", event => {
            event.preventDefault();
            node.classList.remove("drag-target");
            onDrop(event);
        });
    }

    function dimensionInput(label, value, max, onChange) {
        const wrapper = element("label", "", label);
        const input = element("input");
        input.type = "number";
        input.min = "1";
        input.max = max;
        input.step = "1";
        input.value = value;
        input.addEventListener("change", () => onChange(input.valueAsNumber));
        wrapper.append(input);
        return wrapper;
    }

    function resizeTo(width, height) {
        const recipe = current();
        const [maxWidth, maxHeight] = M.dimensions(recipe);
        if (!Number.isInteger(width) || width < 1 || width > maxWidth ||
            !Number.isInteger(height) || height < 1 || height > maxHeight) {
            notice("Для цього рецепта доступно до " + maxWidth + "×" + maxHeight + ".");
            renderRecipe();
            return;
        }
        selected = 0;
        change(next => Object.assign(next, M.resize(next, width, height)));
    }

    function duplicateAxis(axis) {
        const recipe = current();
        const row = axis === "row";
        const position = row ? Math.floor(selected / recipe.width) : selected % recipe.width;
        const width = recipe.width + (row ? 0 : 1);
        const height = recipe.height + (row ? 1 : 0);
        const [maxWidth, maxHeight] = M.dimensions(recipe);
        if (width > maxWidth || height > maxHeight) return;
        change(next => {
            const cells = [];
            for (let y = 0; y < height; y++) for (let x = 0; x < width; x++) {
                const oldX = !row && x > position ? x - 1 : x;
                const oldY = row && y > position ? y - 1 : y;
                cells.push(M.clone(next.cells[oldY * next.width + oldX]));
            }
            Object.assign(next, {width, height, cells});
        });
    }

    function inspector(recipe) {
        const panel = element("div", "inspector");
        if (target === "output" || target === "stage" || target === "transitional") {
            panel.append(element("p", "inspector-title", target === "output" ? "Вибери предмет результату з каталогу."
                : target === "stage" ? "Вибери предмет для етапу " + (stageIndex + 1) + "." : "Вибери проміжний предмет з каталогу."));
            return panel;
        }
        const currentCell = recipe.cells[selected];
        panel.append(element("p", "inspector-title", "Комірка " + (selected % recipe.width + 1) + " × " + (Math.floor(selected / recipe.width) + 1)));
        const controls = element("div", "inspector-tools");
        const mode = element("select");
        mode.setAttribute("aria-label", "Тип комірки");
        options(mode, [["empty", "Порожня"], ["required", "Обов’язкова"], ["optional", "Необов’язкова"]]);
        mode.value = currentCell?.mode ?? "empty";
        mode.addEventListener("change", () => change(next => {
            next.cells[selected] = mode.value === "empty" ? null
                : {mode: mode.value, alternatives: currentCell?.alternatives ?? []};
        }));
        const alternative = element("input");
        alternative.placeholder = "ID предмета або #тег";
        alternative.setAttribute("aria-label", "Інгредієнт або тег");
        alternative.setAttribute("list", "catalog-tags");
        function addAlternative() {
            const value = alternative.value.trim();
            if (!value) return;
            setCellRef(selected, value.startsWith("#") ? {tag: value.slice(1)} : {item: value}, true);
        }
        alternative.addEventListener("keydown", event => {
            if (event.key === "Enter") addAlternative();
        });
        controls.append(mode, alternative, button("Додати варіант", addAlternative));
        const list = element("div", "ref-list");
        for (const [i, ref] of (currentCell?.alternatives ?? []).entries()) {
            const pill = element("span", "ref-pill");
            pill.append(element("span", "", M.refName(ref)), button("×", () => change(next => {
                next.cells[selected].alternatives.splice(i, 1);
            }), "", "Прибрати варіант"));
            list.append(pill);
        }
        panel.append(controls, list);
        return panel;
    }

    function renderBench(recipe) {
        const type = M.describe(recipe.type);
        const bench = element("section", "bench");
        const controls = element("div", "toolbar");
        const [maxWidth, maxHeight] = M.dimensions(recipe);
        const shaped = type[2] === "grid";
        const editable = type[2] !== "reference";
        if (editable) {
            controls.append(dimensionInput(shaped ? "Ширина" : "Входи", recipe.width, maxWidth, w => resizeTo(w, recipe.height)));
            if (shaped) controls.append(dimensionInput("Висота", recipe.height, maxHeight, h => resizeTo(recipe.width, h)));
            const undoButton = button("↶", undo, "", "Скасувати останню зміну");
            const redoButton = button("↷", redo, "", "Повторити останню зміну");
            undoButton.id = "undo";
            redoButton.id = "redo";
            undoButton.disabled = !past.length;
            redoButton.disabled = !future.length;
            const copy = button("Копіювати", () => { clipboard = M.clone(current().cells[selected]); renderRecipe(); });
            const paste = button("Вставити", () => change(next => { next.cells[selected] = M.clone(clipboard); }));
            paste.disabled = clipboard === undefined;
            controls.append(undoButton, redoButton, copy, paste);
            if (shaped) {
                const row = button("+ Рядок", () => duplicateAxis("row"), "", "Дублювати вибраний рядок");
                row.disabled = recipe.height >= maxHeight;
                const column = button("+ Стовпець", () => duplicateAxis("column"), "", "Дублювати вибраний стовпець");
                column.disabled = recipe.width >= maxWidth;
                controls.append(row, column);
            }
            controls.append(button("Очистити", () => change(next => { next.cells.fill(null); })));
        }
        const board = element("div", "board");
        const result = element("div", "result");
        const output = button("", () => configureTarget("output"), "output-slot", "Вибрати предмет результату");
        output.id = "result-slot";
        output.disabled = !editable;
        output.setAttribute("aria-pressed", String(target === "output"));
        output.append(icon({item: recipe.output.id}, 32));
        output.append(element("span", "cell-badge", String(recipe.output.count)));
        dropZone(output, event => {
            const data = event.dataTransfer.getData("text/plain");
            if (editable && data.startsWith("item:") && M.items.has(data.slice(5))) {
                target = "output";
                selectIngredient(data.slice(5));
            }
        });
        result.append(output, element("span", "result-name", recipe.output.id ? displayName(recipe) : "Результат"),
            element("span", "mono", recipe.output.id), element("span", "machine", type[1]));
        const source = !recipe.configuration && M.configuredOriginal(recipe.output.id);
        if (source) result.append(button("Правила ракети", () => change(next => {
            next.configuration = M.clone(source.configuration);
            next.output.components = M.clone(source.output.components);
        }), "", "Підключити чинні правила й компоненти результату"));
        board.append(grid(recipe, editable), element("span", "arrow", "→"), result);
        bench.append(controls, board);
        if (recipe.configuration) {
            const area = M.compartment(recipe);
            const mark = button("Позначити відсік", () => change(next => {
                const {fuel, charge} = next.configuration;
                for (const index of area.interior) if (next.cells[index] === null) {
                    next.cells[index] = {mode: "optional", alternatives: [{item: fuel}, {item: charge}]};
                }
            }), "", "Позначити порожні комірки між паливом і зарядом як нейтральні");
            mark.disabled = !area || ![...area.interior].some(index => recipe.cells[index] === null);
            controls.append(mark);
            const legend = element("div", "legend");
            for (const [label, color] of [["П · паливо", "#c7964f"], ["З · заряд", "#b9816a"], ["◇ · нейтральна", "#5e9985"], ["Корпус", "#7e8966"]]) {
                const key = element("span", "key", label);
                key.style.setProperty("--key", color);
                legend.append(key);
            }
            bench.append(legend);
        }
        if (editable) bench.append(inspector(recipe));
        $("bench-content").replaceChildren(bench);
    }

    function renderSequence(recipe) {
        const panel = $("sequence");
        panel.replaceChildren();
        panel.hidden = recipe.type !== "create:sequenced_assembly";
        if (panel.hidden) return;
        const seq = recipe.sequence ?? {loops: 1, transitional: "", steps: []};
        panel.append(element("h3", "", "Етапи Sequenced Assembly"));
        const fields = element("div", "toolbar");
        fields.append(dimensionInput("Цикли", seq.loops, 2147483647, n => change(next => { next.sequence.loops = n; })),
            button(seq.transitional ? M.refName({item: seq.transitional}) : "Проміжний предмет", () => configureTarget("transitional")),
            button("+ Етап", () => change(next => {
                next.sequence.steps.push({type: "create:deploying", added: []});
            })));
        panel.append(fields);
        const rows = element("div", "sequence-stages");
        seq.steps.forEach((step, index) => {
            const row = element("div", "stage");
            const select = element("select");
            select.setAttribute("aria-label", "Машина етапу " + (index + 1));
            options(select, Object.entries(M.stages));
            select.value = step.type;
            select.addEventListener("change", () => change(next => {
                next.sequence.steps[index] = {type: select.value, added: []};
                target = "cell";
            }));
            const move = offset => change(next => {
                const steps = next.sequence.steps;
                [steps[index], steps[index + offset]] = [steps[index + offset], steps[index]];
                target = "cell";
            });
            const up = button("↑", () => move(-1), "", "Перемістити етап угору");
            up.disabled = index === 0;
            const down = button("↓", () => move(1), "", "Перемістити етап униз");
            down.disabled = index + 1 === seq.steps.length;
            row.append(element("span", "mono", String(index + 1)), select);
            if (step.type === "create:deploying" || step.type === "create:filling") {
                const choose = button(step.added.map(M.refName).join(" / ") || "Обрати вхід", () => configureTarget("stage", index));
                choose.disabled = step.type === "create:filling";
                row.append(choose);
            }
            row.append(up, down, button("×", () => change(next => {
                next.sequence.steps.splice(index, 1);
                target = "cell";
            }), "", "Прибрати етап"));
            rows.append(row);
        });
        panel.append(rows);
        if (recipe.secondaryOutputs?.length) panel.append(element("p", "", "Оригінальні ваги та альтернативні виходи збережено в JSON."));
    }

    function renderOverview(recipe, issues) {
        const rows = element("div", "summary-line");
        const type = M.describe(recipe.type);
        rows.append(element("span", "", recipe.width + "×" + recipe.height),
            element("span", "", type[1]),
            element("span", "", recipe.output.id ? "Вихід " + recipe.output.count + " × " + displayName(recipe) : "Без результату"));
        const required = new Map(), optional = recipe.cells.filter(cell => cell?.mode === "optional").length;
        for (const cell of recipe.cells) {
            if (cell?.mode !== "required" || !cell.alternatives.length) continue;
            const key = cell.alternatives.map(M.refName).join(" / ");
            required.set(key, (required.get(key) ?? 0) + 1);
        }
        const ingredients = element("ul", "ingredient-summary");
        for (const [key, count] of required) ingredients.append(element("li", "", count + " × " + key));
        if (optional) ingredients.append(element("li", "", "◇ " + optional + " необов’язкових"));
        const warnings = element("ul");
        for (const issue of issues) warnings.append(element("li", "validation-" + issue.level, issue.message));
        const grade = element("p", "verified", "Перевірка структури пройдена");
        $("overview").replaceChildren(rows, ingredients, ...(issues.length ? [warnings] : [grade]));
    }

    function renderComparison(recipe) {
        const previous = M.originals.get(recipe.sourceId);
        $("comparison").hidden = !previous;
        if (!previous) return;
        const panels = element("div", "compare-panels");
        for (const [title, value] of [["Чинний", previous], ["Запропонований", recipe]]) {
            const panel = element("div", "compare-panel");
            panel.append(element("h3", "", title + " · " + value.width + "×" + value.height), grid(value, false),
                element("p", "mono", value.output.id + (value.output.id ? " × " + value.output.count : "")));
            panels.append(panel);
        }
        const raw = element("details");
        raw.append(element("summary", "", "Оригінальний JSON"),
            element("pre", "", JSON.stringify(M.sources.get(recipe.sourceId).recipe, null, 2)));
        $("comparison-body").replaceChildren(panels, raw);
    }

    function renderRecipe() {
        const recipe = current();
        if (selected >= recipe.cells.length) selected = 0;
        const issues = M.validate(recipe);
        if ([...saves.values()].some(other => other.uid !== recipe.uid && other.id === recipe.id && other.status === "Approved")) {
            issues.push({level: "error", message: "З таким ID вже є інша погоджена схема."});
        }
        $("recipe-title").textContent = displayName(recipe);
        $("header-id").textContent = recipe.id;
        $("recipe-status").textContent = M.status[recipe.status];
        $("recipe-status").dataset.status = recipe.status;
        $("restore").disabled = !M.originals.has(recipe.sourceId) || recipe.status === "Original";
        $("approve").textContent = recipe.status === "Approved" ? "Відкликати погодження" : "Погодити";
        $("approve").disabled = recipe.status !== "Approved" && issues.some(issue => issue.level === "error");
        $("configuration").hidden = !recipe.configuration;
        if (recipe.configuration) {
            const config = recipe.configuration;
            $("configuration").textContent = config.minCharges + "–" + config.maxCharges + " заряди · мінімум " +
                config.minPropellant + " палива · до " + config.capacity + " разом";
        }
        $("recipe-id").value = recipe.id;
        $("recipe-type").value = recipe.type;
        $("recipe-group").value = recipe.group;
        $("output-count").value = recipe.output.count;
        $("notes").value = recipe.notes;
        const reference = M.describe(recipe.type)[2] === "reference";
        $("recipe-id").disabled = reference;
        $("recipe-type").disabled = reference;
        $("output-count").disabled = reference;
        renderBench(recipe);
        renderSequence(recipe);
        renderOverview(recipe, issues);
        renderComparison(recipe);
    }

    function renderCatalog() {
        const itemSearch = $("item-search").value.trim().toLowerCase();
        const mod = $("mod-filter").value, category = $("category-filter").value;
        const tag = $("tag-filter").value.trim().toLowerCase().replace(/^#/, "");
        let available = [...M.items.values()].filter(item =>
            (!mod || M.namespace(item.id) === mod) && (!category || item.category === category) &&
            (itemSearch.startsWith("#") ? item.tags.some(value => value.includes(itemSearch.slice(1)))
                : !itemSearch || item.id.includes(itemSearch) || item.name.toLowerCase().includes(itemSearch)) &&
            (!tag || item.tags.some(value => value.includes(tag))) &&
            (tab !== "favorites" || favorites.has(item.id)) && (tab !== "used" || used.has(item.id)));
        if (tab === "used") available.sort((a, b) => used.get(b.id) - used.get(a.id));
        const maxPage = Math.max(1, Math.ceil(available.length / pageSize));
        page = Math.min(page, maxPage - 1);
        $("catalog-count").textContent = available.length + " / " + M.items.size;
        $("catalog-page").textContent = (page + 1) + " / " + maxPage;
        $("prev").disabled = page === 0;
        $("next").disabled = page >= maxPage - 1;
        $("pick-hint").textContent = target === "output" ? "Вибір результату" : target === "transitional" ? "Вибір проміжного предмета"
            : target === "stage" ? "Вхід етапу " + (stageIndex + 1) : "Натисни предмет або перетягни його в комірку";
        const nodes = available.slice(page * pageSize, (page + 1) * pageSize).map(item => {
            const box = element("div", "ingredient");
            const pick = button("", () => selectIngredient(item.id), "pick", describeItem(item));
            pick.dataset.item = item.id;
            pick.setAttribute("aria-label", item.name);
            pick.disabled = M.describe(current().type)[2] === "reference";
            pick.draggable = !pick.disabled;
            pick.append(icon({item: item.id}, 28));
            pick.addEventListener("dragstart", event => {
                event.dataTransfer.setData("text/plain", "item:" + item.id);
                event.dataTransfer.effectAllowed = "copy";
            });
            const favorite = button(favorites.has(item.id) ? "★" : "☆", () => {
                if (favorites.has(item.id)) favorites.delete(item.id); else favorites.add(item.id);
                save();
                renderCatalog();
            }, "favorite", "Улюблене · " + item.name);
            favorite.setAttribute("aria-pressed", String(favorites.has(item.id)));
            box.append(pick, favorite);
            return box;
        });
        $("ingredients").replaceChildren(...(nodes.length ? nodes : [element("p", "empty-message",
            tab === "used" ? "Використані предмети з’являться тут." : "Предметів за цими фільтрами немає.")]));
    }

    function render() {
        renderLibrary();
        renderRecipe();
        renderCatalog();
    }

    options($("mod-filter"), [["", "Усі моди"], ...Object.entries(M.mods)]);
    options($("category-filter"), [["", "Усі категорії"], ...Object.entries(categories)]);
    options($("recipe-type"), Object.entries(M.types).map(([id, info]) => [id, info[0]]));
    options($("recipe-group"), Object.entries(M.groups));
    options($("catalog-tags"), [...M.tags.keys()].sort().map(tag => ["#" + tag, "#" + tag]));
    $("recipe-search").addEventListener("input", renderLibrary);
    for (const id of ["item-search", "tag-filter"]) $(id).addEventListener("input", () => {
        clearTimeout(searchTimer);
        searchTimer = setTimeout(() => { page = 0; renderCatalog(); }, 80);
    });
    for (const id of ["mod-filter", "category-filter"]) $(id).addEventListener("change", () => { page = 0; renderCatalog(); });
    for (const key of ["all", "favorites", "used"]) $("tab-" + key).addEventListener("click", () => {
        $("tab-" + tab).setAttribute("aria-pressed", "false");
        tab = key;
        $("tab-" + tab).setAttribute("aria-pressed", "true");
        page = 0;
        renderCatalog();
    });
    $("prev").addEventListener("click", () => { page--; renderCatalog(); });
    $("next").addEventListener("click", () => { page++; renderCatalog(); });

    $("new").addEventListener("click", () => {
        const draft = M.blank();
        saves.set(draft.uid, draft);
        open(draft.uid);
        $("recipe-id").closest("details").open = true;
        $("recipe-id").focus();
    });
    $("duplicate").addEventListener("click", () => {
        const draft = M.clone(current());
        draft.uid = crypto.randomUUID();
        draft.id += "_draft";
        draft.status = "Draft";
        saves.set(draft.uid, draft);
        open(draft.uid);
    });
    $("restore").addEventListener("click", () => {
        const recipe = current();
        const original = M.clone(M.originals.get(recipe.sourceId));
        past.push(recipe);
        future = [];
        target = "cell";
        selected = 0;
        write(recipe.uid === original.uid ? original : {...original, uid: recipe.uid, id: recipe.id, status: "Draft"});
    });
    $("approve").addEventListener("click", () => {
        const recipe = current();
        if (recipe.status === "Approved") {
            change(next => { next.status = "Draft"; }, true);
        } else if (!M.validate(recipe).some(issue => issue.level === "error")) {
            change(next => { next.status = "Approved"; }, true);
        }
    });
    $("recipe-id").addEventListener("change", event => change(recipe => { recipe.id = event.target.value.trim(); }));
    $("recipe-group").addEventListener("change", event => change(recipe => { recipe.group = event.target.value; }));
    $("notes").addEventListener("change", event => change(recipe => { recipe.notes = event.target.value; }));
    $("output-count").addEventListener("change", event => change(recipe => { recipe.output.count = event.target.valueAsNumber || 0; }));
    $("recipe-type").addEventListener("change", event => {
        const type = event.target.value;
        const layout = M.describe(type)[2];
        if (layout === "reference") { renderRecipe(); return; }
        target = "cell";
        change(recipe => {
            recipe.type = type;
            const [maxWidth, maxHeight] = M.dimensions(recipe);
            // Keep positions as entered. Invalid dimensions show in validation until the user resizes.
            if (layout !== "grid") {
                recipe.cells = recipe.cells.filter(cell => cell !== null);
                if (!recipe.cells.length) recipe.cells = Array(maxWidth === 2 ? 2 : 1).fill(null);
                recipe.width = recipe.cells.length;
                recipe.height = 1;
            } else if (recipe.height > maxHeight || recipe.width > maxWidth) {
                notice("Перевір розміри сітки для вибраного типу.");
            }
            if (layout === "sequence") recipe.sequence ??= {loops: 1, transitional: "", steps: []};
        });
    });
    $("export").addEventListener("click", () => {
        const exported = JSON.stringify(project(), null, 2);
        const link = element("a");
        link.href = URL.createObjectURL(new Blob([exported], {type: "application/json"}));
        link.download = "rocket_recipe_designs.json";
        link.click();
        setTimeout(() => URL.revokeObjectURL(link.href), 1000);
        notice("Експортовано рецептів: " + saves.size + ". Погоджені: " + [...saves.values()].filter(recipe => recipe.status === "Approved").length + ".");
    });
    $("import").addEventListener("click", () => $("import-file").click());
    $("import-file").addEventListener("change", async event => {
        const file = event.target.files[0];
        if (!file) return;
        try {
            const data = M.readProject(await file.text());
            if (saves.size && !confirm("Імпорт замінить локальні чернетки в редакторі. Експортуй їх спочатку, якщо хочеш зберегти обидва набори.")) return;
            hydrate(data);
            save();
            render();
            notice("Імпортовано рецептів: " + data.recipes.length + ".");
        } catch (error) {
            notice(error.message);
        } finally {
            event.target.value = "";
        }
    });
    document.addEventListener("keydown", event => {
        if (event.target.matches("input, textarea, select")) return;
        if ((event.ctrlKey || event.metaKey) && ["z", "y"].includes(event.key.toLowerCase())) {
            event.preventDefault();
            if (event.shiftKey || event.key.toLowerCase() === "y") redo(); else undo();
        } else if (event.key === "Delete" && target === "cell" && M.describe(current().type)[2] !== "reference") {
            change(next => { next.cells[selected] = null; });
        }
    });
    try {
        const existing = localStorage.getItem(storageKey);
        hydrate(existing ? M.readProject(existing) : project());
    } catch (error) {
        hydrate(project());
        notice("Локальні чернетки недоступні. Можна відкрити збережений JSON.");
    }
    if (!M.items.size) notice("Потрібен знімок реєстру предметів. Інструкція з генерації є в README.md поруч із редактором.");
    try {
        if (localStorage.getItem(storageKey)) $("save-status").textContent = "Локальний проєкт";
        else $("save-status").textContent = "Локальні чернетки";
    } catch { $("save-status").textContent = "Доступний ручний експорт"; }
    render();
})();
