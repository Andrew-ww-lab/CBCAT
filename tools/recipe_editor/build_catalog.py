"""Build browser data from the captured runtime registry and installed recipes."""
import argparse
import json
import re
import shutil
from pathlib import Path
from zipfile import ZipFile


EDITOR = Path(__file__).resolve().parent
ROOT = EDITOR.parent.parent
RESOURCES = ROOT / "src/main/resources"
ROCKET_PREFIX = "cbcatfix:mechanical_crafting/rockets/"

EXTRA_RECIPES = {
    "Fuel": [
        "cbcatfix:mixing/rocket_propellant_mixture",
        "cbcatfix:compacting/solid_rocket_propellant",
        "createbigcannons:mixing/congealed_nitro",
        "create:crushing/netherrack",
    ],
    "Equipment": [
        "cbcatfix:rocket_control_module",
        "cbc_at:munition/rocket/rocket_fuzing",
        "create:crafting/materials/electron_tube",
        "create:sequenced_assembly/precision_mechanism",
    ],
    "Components": [
        "create:pressing/iron_ingot",
        "createbigcannons:compacting/forge_steel_ingot",
        "cbc_at:munition/autocannon/he_item",
        "cbc_at:munition/autocannon/hei_item",
        "createbigcannons:flak_autocannon_round",
        *["cbc_at:munition/heavy_autocannon_munition/ha_" + kind + "_item"
          for kind in ("smoke", "he", "hef", "heat")],
        "cbcatfix:ha_flak_item",
        "createbigcannons:he_shell",
        "cbcatfix:heat_shell",
        "cbcatfix:flak_shell",
        *["cbcatfix:mechanical_crafting/cluster_" + kind for kind in ("he", "hef", "flak", "smoke")],
    ],
}


def rule_constants():
    source = (ROOT / "src/main/java/com/cbcatfix/rocket/RocketStackFactory.java").read_text(encoding="utf-8")
    constants = {name: int(number) for name, number in re.findall(
        r"int (MIN_CHARGES|MAX_CHARGES|MIN_PROPELLANT)\s*=\s*(\d+)", source)}
    capacities = {name: int(number) for name, number in re.findall(
        r"case (SMALL|MEDIUM|BIG) -> (\d+);", source)}
    assert len(constants) == len(capacities) == 3
    return constants | capacities


def recipe_resource(recipe_id):
    namespace, path = recipe_id.split(":", 1)
    resource = f"data/{namespace}/recipe/{path}.json"
    local = RESOURCES / resource
    if local.is_file():
        return json.loads(local.read_bytes())
    dependencies = json.loads((ROOT / "libs/dependencies.json").read_text(encoding="utf-8"))
    for entry in dependencies["local_dependencies"]:
        name = entry["file"]
        if not name.startswith(("create-1.", "createbigcannons-", "cbc_at_")):
            continue
        with ZipFile(ROOT / "libs" / name) as jar:
            try:
                return json.loads(jar.read(resource))
            except KeyError:
                continue
    raise ValueError(f"Missing recipe resource for active ID {recipe_id}")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("capture", type=Path, help="Folder containing snapshot.json and inventory atlases")
    args = parser.parse_args()
    snapshot = json.loads((args.capture / "snapshot.json").read_bytes())
    rules = rule_constants()
    entries = {}
    for recipe_id in snapshot.pop("activeRecipes"):
        if recipe_id.startswith(ROCKET_PREFIX):
            suffix = recipe_id.removeprefix(ROCKET_PREFIX)
            group, tier = ("Medium", "MEDIUM") if suffix.startswith("medium_") else (
                ("Large", "BIG") if suffix.startswith("big_") else ("Small", "SMALL"))
            entries[recipe_id] = (group, tier)
        else:
            for group, ids in EXTRA_RECIPES.items():
                if recipe_id in ids:
                    entries[recipe_id] = (group, None)
    if sum(recipe_id.startswith(ROCKET_PREFIX) for recipe_id in entries) != 12:
        raise ValueError("Capture needs all twelve active rocket families")

    output = EDITOR / "generated"
    output.mkdir(exist_ok=True)
    for atlas in args.capture.glob("icons-*.png"):
        shutil.copyfile(atlas, output / atlas.name)
    snapshot["recipes"] = []
    for recipe_id, (group, tier) in sorted(entries.items()):
        recipe = {"id": recipe_id, "group": group, "recipe": recipe_resource(recipe_id)}
        if tier:
            recipe["configuration"] = {
                "mode": "cbcatfix:rocket_compartment",
                "capacity": rules[tier],
                "minCharges": rules["MIN_CHARGES"],
                "maxCharges": rules["MAX_CHARGES"],
                "minPropellant": rules["MIN_PROPELLANT"],
                "fuel": "cbcatfix:solid_rocket_propellant",
                "charge": recipe["recipe"]["key"]["W"]["item"],
            }
        snapshot["recipes"].append(recipe)
    js = "window.RECIPE_EDITOR_CATALOG = " + json.dumps(snapshot, ensure_ascii=False, separators=(",", ":")) + ";\n"
    (output / "catalog.js").write_text(js, encoding="utf-8")
    print(f"Local catalog built with {len(snapshot['items'])} registered items and {len(entries)} active recipes")


if __name__ == "__main__":
    main()
