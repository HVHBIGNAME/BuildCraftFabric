"""Regenerate the port's block assets from the pinned, local BuildCraft source checkout."""

import hashlib
import json
import shutil
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
RESOURCES = ROOT / "src/main/resources"
UPSTREAM = ROOT / ".reference/buildcraft/buildcraft_resources/assets"
MANIFEST = []
SIDES = ("down", "up", "north", "south", "west", "east")
ROTATIONS = {"up": {}, "down": {"x": 180}, "north": {"x": 90},
             "south": {"x": 90, "y": 180}, "west": {"x": 90, "y": 270}, "east": {"x": 90, "y": 90}}


def write(path, value):
    target = RESOURCES / path
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_text(json.dumps(value, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def texture(source, destination):
    source = UPSTREAM / source
    target = RESOURCES / f"assets/buildcraft/textures/{destination}.png"
    target.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(source, target)
    MANIFEST.append({"source": source.relative_to(UPSTREAM).as_posix(),
                     "destination": target.relative_to(RESOURCES).as_posix(),
                     "sha256": hashlib.sha256(source.read_bytes()).hexdigest()})
    return f"buildcraft:{destination}"


def cuboid(start, end, material, uv=None):
    faces = {side: {"texture": material} for side in SIDES}
    if uv is not None:
        for face in faces.values():
            face["uv"] = uv
    return {"from": start, "to": end, "faces": faces}


def model(name, textures, elements):
    write(f"assets/buildcraft/models/block/{name}.json", {
        "parent": "minecraft:block/block", "textures": textures, "elements": elements})


def block_item(name, block_model=None):
    write(f"assets/buildcraft/items/{name}.json", {
        "model": {"type": "minecraft:model", "model": f"buildcraft:block/{block_model or name}"}})
    write(f"data/buildcraft/loot_table/blocks/{name}.json", {
        "type": "minecraft:block", "pools": [{"rolls": 1, "entries": [
            {"type": "minecraft:item", "name": f"buildcraft:{name}"}],
            "conditions": [{"condition": "minecraft:survives_explosion"}]}]})


def recipe(name, pattern, key, count=1):
    write(f"data/buildcraft/recipe/{name}.json", {
        "type": "minecraft:crafting_shaped", "category": "misc", "pattern": pattern,
        "key": key, "result": {"id": f"buildcraft:{name}", "count": count}})
    unlock(name, next(iter(key.values())))


def shapeless(name, ingredients):
    write(f"data/buildcraft/recipe/{name}.json", {
        "type": "minecraft:crafting_shapeless", "category": "misc", "ingredients": ingredients,
        "result": {"id": f"buildcraft:{name}", "count": 1}})
    unlock(name, ingredients[0])


def unlock(name, ingredient):
    write(f"data/buildcraft/advancement/recipes/{name}.json", {
        "parent": "minecraft:recipes/root", "criteria": {
            "has_material": {"trigger": "minecraft:inventory_changed", "conditions": {
                "items": [{"items": ingredient}]}},
            "has_recipe": {"trigger": "minecraft:recipe_unlocked", "conditions": {"recipes": [f"buildcraft:{name}"]}}},
        "requirements": [["has_material", "has_recipe"]], "rewards": {"recipes": [f"buildcraft:{name}"]}})


def pipes(flow="item"):
    ingredients = {"wood": "#minecraft:planks", "cobblestone": "#c:cobblestones/normal",
                   "stone": "minecraft:stone", "gold": "minecraft:gold_ingot", "iron": "minecraft:iron_ingot",
                   "sandstone": "minecraft:sandstone", "void": "minecraft:black_dye"}
    arms = {"down": ([4, 0, 4], [12, 4, 12]), "up": ([4, 12, 4], [12, 16, 12]),
            "north": ([4, 4, 0], [12, 12, 4]), "south": ([4, 4, 12], [12, 12, 16]),
            "west": ([0, 4, 4], [4, 12, 12]), "east": ([12, 4, 4], [16, 12, 12])}
    for kind, material in ingredients.items():
        name = f"pipe_{kind}_{flow}"
        directional = kind in ("wood", "iron")
        source = f"{kind}_{flow}" + ("_clear" if directional else "")
        base = texture(f"buildcrafttransport/textures/pipes/{source}.png", f"block/{name}")
        textures = {"pipe": {"sprite": base, "force_translucent": True}, "particle": base}
        model(name, textures, [cuboid([4, 4, 4], [12, 12, 12], "#pipe")])
        multipart = [{"apply": {"model": f"buildcraft:block/{name}"}}]
        filled = None
        if directional:
            filled = texture(f"buildcrafttransport/textures/pipes/{kind}_{flow}_filled.png", f"block/{name}_filled")
        for side, (start, end) in arms.items():
            arm = f"{name}_{side}"
            model(arm, textures, [cuboid(start, end, "#pipe")])
            condition = {side: "true"}
            if directional:
                condition["facing"] = "|".join(other for other in SIDES if other != side)
                model(arm + "_filled", {"pipe": {"sprite": filled, "force_translucent": True}, "particle": filled},
                      [cuboid(start, end, "#pipe")])
                multipart.append({"when": {side: "true", "facing": side},
                                  "apply": {"model": f"buildcraft:block/{arm}_filled"}})
            multipart.append({"when": condition, "apply": {"model": f"buildcraft:block/{arm}"}})
        write(f"assets/buildcraft/blockstates/{name}.json", {"multipart": multipart})
        block_item(name)
        if flow == "fluid":
            shapeless(name, [f"buildcraft:pipe_{kind}_item", "buildcraft:pipe_sealant"])
        elif flow == "item":
            recipe(name, ["lgr"], {"l": material, "g": "minecraft:glass",
                                   "r": "minecraft:redstone" if kind == "void" else material}, 8)
        else:
            block_item(name)


def power_pipes():
    ingredients = {"wood": "#minecraft:planks", "cobblestone": "#c:cobblestones/normal",
                   "stone": "minecraft:stone", "gold": "minecraft:gold_ingot", "iron": "minecraft:iron_ingot",
                   "diamond": "minecraft:diamond"}
    for kind in ("wood", "cobblestone", "stone", "gold", "iron", "diamond"):
        name = f"pipe_{kind}_power"
        directional = kind in ("wood", "iron")
        source = f"{kind}_power" + ("_clear" if directional else "")
        base = texture(f"buildcrafttransport/textures/pipes/{source}.png", f"block/{name}")
        model(name, {"pipe": {"sprite": base, "force_translucent": True}, "particle": base},
              [cuboid([4, 4, 4], [12, 12, 12], "#pipe")])
        multipart = [{"apply": {"model": f"buildcraft:block/{name}"}}]
        for side, (start, end) in {"down": ([4, 0, 4], [12, 4, 12]), "up": ([4, 12, 4], [12, 16, 12]),
                                   "north": ([4, 4, 0], [12, 12, 4]), "south": ([4, 4, 12], [12, 12, 16]),
                                   "west": ([0, 4, 4], [4, 12, 12]), "east": ([12, 4, 4], [16, 12, 12])}.items():
            arm = f"{name}_{side}"
            model(arm, {"pipe": {"sprite": base, "force_translucent": True}, "particle": base}, [cuboid(start, end, "#pipe")])
            multipart.append({"when": {side: "true"}, "apply": {"model": f"buildcraft:block/{arm}"}})
        write(f"assets/buildcraft/blockstates/{name}.json", {"multipart": multipart})
        block_item(name)


def engines():
    for kind, old, module in (("redstone", "wood", "buildcraftcore"), ("stirling", "stone", "buildcraftenergy")):
        name = f"engine_{kind}"
        back = texture(f"{module}/textures/blocks/engine/{old}/back.png", f"block/{name}_back")
        side_tex = texture(f"{module}/textures/blocks/engine/{old}/side.png", f"block/{name}_side")
        variants = {}
        for stage, color in enumerate(("blue", "green", "yellow", "red", "overheat")):
            trunk = texture(f"buildcraftlib/textures/blocks/engine/trunk_{color}.png", f"block/engine_trunk_{color}")
            for stroke in range(5):
                model_name = f"{name}_{stage}_{stroke}"
                bottom = cuboid([0, 0, 0], [16, 4, 16], "#side")
                head = cuboid([0, 4 + stroke * 2, 0], [16, 8 + stroke * 2, 16], "#side")
                for element in (bottom, head):
                    for face in ("down", "up"):
                        element["faces"][face]["texture"] = "#back"
                model(model_name, {"back": back, "side": side_tex, "trunk": trunk, "particle": side_tex},
                      [bottom, cuboid([4, 4, 4], [12, 16, 12], "#trunk"), head])
                for facing, rotation in ROTATIONS.items():
                    variants[f"facing={facing},stage={stage},stroke={stroke}"] = {
                        "model": f"buildcraft:block/{model_name}", **rotation}
        write(f"assets/buildcraft/blockstates/{name}.json", {"variants": variants})
        block_item(name, f"{name}_0_2")
        recipe(name, ["www", " g ", "GpG"], {
            "w": "#minecraft:planks" if kind == "redstone" else "#c:cobblestones/normal",
            "g": "minecraft:glass", "G": "#c:gears/wooden" if kind == "redstone" else "#c:gears/stone",
            "p": "minecraft:piston"})


def update_metadata():
    english = {"wood": "Wooden", "cobblestone": "Cobblestone", "stone": "Stone", "gold": "Golden",
               "iron": "Iron", "sandstone": "Sandstone", "void": "Void"}
    russian = {"wood": "Деревянная", "cobblestone": "Булыжниковая", "stone": "Каменная", "gold": "Золотая",
               "iron": "Железная", "sandstone": "Песчаниковая", "void": "Пустотная"}
    for locale, words in (("en_us", english), ("ru_ru", russian)):
        path = f"assets/buildcraft/lang/{locale}.json"
        translations = json.loads((RESOURCES / path).read_text(encoding="utf-8"))
        for kind, word in words.items():
            translations[f"block.buildcraft.pipe_{kind}_item"] = word + (" Transport Pipe" if locale == "en_us" else " транспортная труба")
            translations[f"block.buildcraft.pipe_{kind}_fluid"] = word + (" Fluid Pipe" if locale == "en_us" else " жидкостная труба")
        translations["block.buildcraft.tank"] = "Tank" if locale == "en_us" else "Резервуар"
        translations["block.buildcraft.pump"] = "Pump" if locale == "en_us" else "Насос"
        translations["item.buildcraft.pipe_sealant"] = "Pipe Sealant" if locale == "en_us" else "Герметик для труб"
        translations["block.buildcraft.engine_redstone"] = "Redstone Engine" if locale == "en_us" else "Редстоуновый двигатель"
        translations["block.buildcraft.engine_stirling"] = "Stirling Engine" if locale == "en_us" else "Двигатель Стирлинга"
        translations["block.buildcraft.quarry"] = "Quarry" if locale == "en_us" else "Карьер"
        translations["block.buildcraft.landmark"] = "Land Mark" if locale == "en_us" else "Метка области"
        translations["block.buildcraft.frame"] = "Quarry Frame" if locale == "en_us" else "Рама карьера"
        translations["message.buildcraft.quarry_status"] = "MJ: %s | Y: %s | %s"
        write(path, translations)
    tag = "data/buildcraft/tags/block/wrench_rotatable.json"
    content = json.loads((RESOURCES / tag).read_text(encoding="utf-8"))
    for name in ("pipe_wood_item", "pipe_iron_item", "pipe_wood_fluid", "pipe_iron_fluid", "engine_redstone", "engine_stirling"):
        value = f"buildcraft:{name}"
        if value not in content["values"]:
            content["values"].append(value)
    write(tag, content)


def builders():
    quarry = {face: texture(f"buildcraftbuilders/textures/blocks/quarry/normal/{face}.png", f"block/quarry_{face}")
              for face in ("front", "back", "side", "top", "bottom")}
    write("assets/buildcraft/models/block/quarry.json", {"parent": "minecraft:block/cube", "textures": {
        "particle": quarry["side"], "down": quarry["bottom"], "up": quarry["top"], "north": quarry["front"],
        "south": quarry["back"], "east": quarry["side"], "west": quarry["side"]}})
    write("assets/buildcraft/blockstates/quarry.json", {"variants": {
        f"facing={direction}": {"model": "buildcraft:block/quarry", "y": rotation}
        for direction, rotation in (("north", 0), ("east", 90), ("south", 180), ("west", 270))}})
    block_item("quarry")
    recipe("quarry", ["iri", "gig", "dpd"], {"i": "#c:gears/iron", "r": "minecraft:redstone",
           "g": "#c:gears/gold", "d": "#c:gears/diamond", "p": "minecraft:diamond_pickaxe"})
    frame = texture("buildcraftbuilders/textures/blocks/frame/default.png", "block/frame")
    textures = {"frame": {"sprite": frame, "force_translucent": True}, "particle": frame}
    model("frame", textures, [cuboid([4, 4, 4], [12, 12, 12], "#frame")])
    multipart = [{"apply": {"model": "buildcraft:block/frame"}}]
    for side, (start, end) in {
        "down": ([4, 0, 4], [12, 4, 12]), "up": ([4, 12, 4], [12, 16, 12]),
        "north": ([4, 4, 0], [12, 12, 4]), "south": ([4, 4, 12], [12, 12, 16]),
        "west": ([0, 4, 4], [4, 12, 12]), "east": ([12, 4, 4], [16, 12, 12])}.items():
        model(f"frame_{side}", textures, [cuboid(start, end, "#frame")])
        multipart.append({"when": {side: "true"}, "apply": {"model": f"buildcraft:block/frame_{side}"}})
    write("assets/buildcraft/blockstates/frame.json", {"multipart": multipart})
    block_item("frame")
    marker = texture("buildcraftcore/textures/blocks/marker_volume.png", "block/landmark")
    model("landmark", {"marker": marker, "particle": marker}, [cuboid([6, 0, 6], [10, 10, 10], "#marker")])
    write("assets/buildcraft/blockstates/landmark.json", {"variants": {"": {"model": "buildcraft:block/landmark"}}})
    block_item("landmark")
    recipe("landmark", ["l", "t"], {"l": "minecraft:lapis_lazuli", "t": "minecraft:redstone_torch"})


def fluids():
    sealant = texture("buildcrafttransport/textures/items/pipewaterproof.png", "item/pipe_sealant")
    write("assets/buildcraft/models/item/pipe_sealant.json", {
        "parent": "minecraft:item/generated", "textures": {"layer0": sealant}})
    write("assets/buildcraft/items/pipe_sealant.json", {
        "model": {"type": "minecraft:model", "model": "buildcraft:item/pipe_sealant"}})
    shapeless("pipe_sealant", [["minecraft:green_dye", "minecraft:slime_ball"]])
    tank = {face: texture(f"buildcraftfactory/textures/blocks/tank/{face}.png", f"block/tank_{face}")
            for face in ("side", "end")}
    body = cuboid([2, 0, 2], [14, 16, 14], "#side")
    for face in ("up", "down"):
        body["faces"][face]["texture"] = "#end"
    model("tank", {**{face: {"sprite": sprite, "force_translucent": True} for face, sprite in tank.items()},
                   "particle": tank["side"]}, [body])
    write("assets/buildcraft/blockstates/tank.json", {"variants": {"": {"model": "buildcraft:block/tank"}}})
    block_item("tank")
    recipe("tank", ["ggg", "g g", "ggg"], {"g": "minecraft:glass"})
    pump = {face: texture(f"buildcraftfactory/textures/blocks/pump/{face}.png", f"block/pump_{face}")
            for face in ("top", "bottom", "side", "tube")}
    write("assets/buildcraft/models/block/pump.json", {"parent": "minecraft:block/cube", "textures": {
        "particle": pump["side"], "up": pump["top"], "down": pump["bottom"],
        **{face: pump["side"] for face in ("north", "south", "east", "west")}}})
    write("assets/buildcraft/blockstates/pump.json", {"variants": {"": {"model": "buildcraft:block/pump"}}})
    block_item("pump")
    recipe("pump", ["iri", "igi", "tbt"], {"i": "minecraft:iron_ingot", "r": "minecraft:redstone",
            "g": "#c:gears/iron", "t": "buildcraft:tank", "b": "minecraft:bucket"})
    pipes("fluid")


def silicon_robotics():
    def cube_machine(name, module, folder, faces):
        textures = {face: texture(f"{module}/textures/blocks/{folder}/{source}.png", f"block/{name}_{face}")
                    for face, source in faces.items()}
        write(f"assets/buildcraft/models/block/{name}.json", {"parent": "minecraft:block/cube", "textures": {
            "particle": textures[next(iter(textures))], "down": textures.get("down", next(iter(textures.values()))),
            "up": textures.get("up", next(iter(textures.values()))),
            "north": textures.get("side", next(iter(textures.values()))),
            "south": textures.get("side", next(iter(textures.values()))),
            "east": textures.get("side", next(iter(textures.values()))),
            "west": textures.get("side", next(iter(textures.values())))}})
        write(f"assets/buildcraft/blockstates/{name}.json", {"variants": {"": {"model": f"buildcraft:block/{name}"}}})
        block_item(name)

    cube_machine("assembly_table", "buildcraftsilicon", "table/assembly",
                 {"up": "top", "down": "bottom", "side": "side"})
    cube_machine("laser", "buildcraftsilicon", "laser", {"up": "top", "down": "bottom", "side": "side"})
    cube_machine("zone_planner", "buildcraftrobotics", "zone_planner", {"up": "top", "down": "default", "side": "front"})
    for name in ("builder", "filler", "refinery"):
        write(f"assets/buildcraft/models/block/{name}.json", {
            "parent": "minecraft:block/cube_all", "textures": {"all": "minecraft:block/iron_block"}})
        write(f"assets/buildcraft/blockstates/{name}.json", {"variants": {
            "": {"model": f"buildcraft:block/{name}"}}})
        block_item(name)
    write("assets/buildcraft/models/block/engine_combustion.json", {
        "parent": "minecraft:block/cube_all", "textures": {"all": "minecraft:block/iron_block"}})
    write("assets/buildcraft/blockstates/engine_combustion.json", {"variants": {
        f"facing={direction},stage={stage},stroke={stroke}": {"model": "buildcraft:block/engine_combustion"}
        for direction in ("north", "south", "east", "west", "up", "down")
        for stage in range(5) for stroke in range(5)}})
    block_item("engine_combustion")


if __name__ == "__main__":
    if not UPSTREAM.is_dir():
        raise SystemExit("Missing .reference/buildcraft: restore the pinned source checkout first.")
    pipes()
    engines()
    builders()
    fluids()
    power_pipes()
    silicon_robotics()
    update_metadata()
    manifest = {entry["destination"]: entry for entry in MANIFEST}
    (ROOT / "docs/asset-provenance.json").write_text(json.dumps({
        "upstream_commit": "74463a28c1784cc28a716dfd5c989df012b34b91", "license": "MMPL-1.0.1",
        "textures": list(manifest.values())}, indent=2) + "\n", encoding="utf-8")
    print(f"Generated BuildCraft resources; copied {len(manifest)} unique upstream textures.")
