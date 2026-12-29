"""Standalone JEI recipe-lock source/bytecode regressions; no network, Gradle, or JDK needed.

Run: python -B src/test/python/test_recipe_lock_jei.py -v
Fixtures use these environment overrides, or exact-version NeoForge JEI Gradle cache entries
under GRADLE_USER_HOME (default: Path.home() / ".gradle"):
  RECIPE_LOCK_JEI_JAR: the project's JEI build from gradle.properties
Missing cached jars are explicit per-version skips; overrides must exist and present jars must validate.
No fixtures are downloaded or changed. These static tests do NOT perform Mixin transformation,
JVM linking, or tooltip behavior tests. For actual Mixin transformation and Java 25 linking, use
python -B src/test/python/run_jei_mixin_smoke.py --runtime all (requested runtimes must be available).
"""

import json
import os
from pathlib import Path
import re
import struct
import unittest
from zipfile import BadZipFile, ZipFile

from test_recipe_lock_ae_adapters import (
    ClassContract, ROOT, annotations, cached_jar, declaration_parts, descriptor, source,
)


SLOT = "mezz/jei/library/gui/ingredients/RecipeSlot"
LAYOUT = "mezz/jei/library/gui/recipes/RecipeLayout"
CATEGORY = "mezz/jei/api/recipe/category/IRecipeCategory"
VIEW = "mezz/jei/api/gui/ingredient/IRecipeSlotView"
DRAWABLE = "mezz/jei/api/gui/ingredient/IRecipeSlotDrawable"
BUILDER = "Lmezz/jei/api/gui/builder/ITooltipBuilder;"
INGREDIENT = "Lmezz/jei/library/ingredients/SlotIngredient;"
DRAW_DESC = "(Lnet/minecraft/client/gui/GuiGraphicsExtractor;II)V"
SLOT_TOOLTIP = ("addTooltip", "(" + BUILDER + ")V")
CATEGORY_TOOLTIP = ("getTooltip", "(" + BUILDER + "Ljava/lang/Object;"
                    "Lmezz/jei/api/gui/ingredient/IRecipeSlotsView;DD)V")
CATEGORY_TARGET = "L" + CATEGORY + ";" + "".join(CATEGORY_TOOLTIP)
RICH_CALLBACK = ("mezz/jei/api/gui/ingredient/IRecipeSlotRichTooltipCallback", "onRichTooltip",
                 "(L" + VIEW + ";" + BUILDER + ")V")
VERSIONS = dict(re.findall(r"^(minecraft_version|jei_version)=(\S+)",
                           (ROOT / "gradle.properties").read_text(encoding="utf-8"), re.M))
RUNTIMES = {
    VERSIONS["jei_version"]: ("RECIPE_LOCK_JEI_JAR", cached_jar(
        "mezz.jei", f"jei-{VERSIONS['minecraft_version']}-neoforge", VERSIONS["jei_version"])),
}


def selector(annotation):
    return re.search(r'method\s*=\s*"([^"]+)"', annotation).group(1)


def method_key(selected):
    name, desc = selected.split("(", 1)
    return name, "(" + desc


def imports_for(text):
    return {**{path.rsplit(".", 1)[1]: path for path in re.findall(r"^import ([\w.]+);", text, re.M)},
            "R": "java.lang.Object"}  # RecipeLayout's erased recipe type.


def handler_signature(text, declaration):
    imports = imports_for(text)
    static, result, args = declaration_parts(declaration, imports)
    return static, "(" + "".join(descriptor(arg, imports) for arg in args[:-1]) + ")" + result, args[-1]


def body(text, declaration):
    start = text.index("{", text.index(declaration) + len(declaration))
    depth, end = 1, start + 1
    while depth:
        depth += (text[end] == "{") - (text[end] == "}")
        end += 1
    return " ".join(text[start + 1:end - 1].split())


class JeiContract(ClassContract):
    """Reuse the class reader, adding only exact overloads and lambda bootstrap edges."""

    def method(self, key):
        return (key, self.methods[key]) if isinstance(key, tuple) else super().method(key)

    def calls(self, key):
        code = self.methods[key][1]
        for pos, op, ref in self.instructions(key):
            if 182 <= op <= 185:
                yield pos, ref
            elif op == 186:
                dynamic = self.cp[struct.unpack_from(">H", code, pos + 1)[0]][1]
                for argument in self.bootstraps[dynamic[0]]:
                    tag, value = self.cp[argument]
                    if tag == 15:  # The actual lambda implementation handle, not a name-based guess.
                        yield pos, self.ref(struct.unpack_from(">H", value, 1)[0])

    def path_to(self, start, target):
        pending, seen = [(start, [start])], set()
        while pending:
            key, path = pending.pop()
            if key == target:
                return path
            if key in seen:
                continue
            seen.add(key)
            for _, (owner, name, desc) in self.calls(key):
                called = (name, desc)
                if owner == self.name and called in self.methods:
                    pending.append((called, path + [called]))
        return []


class JeiWiringTests(unittest.TestCase):
    def test_slot_hook_has_exact_selector_required_injection_and_output_only_real_append(self):
        text = source("JeiRecipeLockSlotMixin")
        (ann, declaration), = annotations(text, "Inject")
        self.assertEqual(SLOT_TOOLTIP, method_key(selector(ann)))
        self.assertRegex(ann, r'at\s*=\s*@At\("TAIL"\)')
        self.assertNotRegex(ann, r"\brequire\s*=\s*0\b")
        self.assertEqual((False, SLOT_TOOLTIP[1], "CallbackInfo"), handler_signature(text, declaration))
        self.assertEqual(
            "if (((IRecipeSlotView) this).getRole() == RecipeIngredientRole.OUTPUT) { "
            "RecipeLockTooltips.appendCurrentRecipe(tooltip::add); }", body(text, declaration))
        self.assertEqual(VIEW.replace("/", "."), imports_for(text)["IRecipeSlotView"])
        self.assertEqual("mezz.jei.api.recipe.RecipeIngredientRole", imports_for(text)["RecipeIngredientRole"])

    def test_mixins_are_client_only_jei_gated_and_use_the_real_tooltip_helper(self):
        config = json.loads((ROOT / "src/main/resources/molecularmanipulator.mixins.json").read_text(encoding="utf-8"))
        self.assertTrue(config["required"])
        self.assertEqual(1, config["injectors"]["defaultRequire"])
        plugin = (ROOT / "src/main/java" / (config["plugin"].replace(".", "/") + ".java")).read_text(encoding="utf-8")
        for name, target in (("JeiRecipeLockSlotMixin", SLOT), ("JeiRecipeLockLayoutMixin", LAYOUT)):
            with self.subTest(mixin=name):
                self.assertEqual(1, config["client"].count(name))
                self.assertNotIn(name, config["mixins"] + config.get("server", []))
                text = source(name)
                mixin = list(annotations(text, "Mixin"))
                self.assertEqual(1, len(mixin))
                self.assertIn('targets = "' + target.replace("/", ".") + '"', mixin[0][0])
                self.assertIn("remap = false", mixin[0][0])
                self.assertEqual("com.atir.molecularmanipulator.client.RecipeLockTooltips",
                                 imports_for(text)["RecipeLockTooltips"])
                gates = [(condition, result) for condition, result in re.findall(
                    r"if\s*\(([^{}]+)\)\s*\{([^{}]+)\}", plugin)
                         if 'mixinClassName.endsWith(".' + name + '")' in condition]
                self.assertEqual(1, len(gates))
                self.assertEqual('return loadingModList != null && '
                                 'loadingModList.getModFileById("jei") != null;', " ".join(gates[0][1].split()))


class JeiRuntimeContractTests(unittest.TestCase):
    def fixture(self, version):
        env, fallback = RUNTIMES[version]
        configured = os.environ.get(env)
        if configured is not None and not configured.strip():
            self.fail(f"{env} is empty; set it to the JEI {version} JAR or unset it to use the cache")
        path = Path(configured).expanduser() if configured is not None else fallback
        if path is None or not path.is_file():
            message = f"JEI {version} fixture absent: {path}; set {env} to an existing JAR"
            if configured is not None:
                self.fail(message)
            self.skipTest(message)
        try:
            with ZipFile(path) as jar:
                self.assertIsNone(jar.testzip(), f"JEI {version} fixture failed its ZIP CRC check: {path}")
                metadata = jar.read("META-INF/neoforge.mods.toml").decode("utf-8")
                mods = [block for block in re.findall(r"\[\[mods\]\](.*?)(?=\[\[|\Z)", metadata, re.S)
                        if re.search(r'modId\s*=\s*"jei"', block)]
                self.assertEqual(1, len(mods), f"Not a NeoForge JEI fixture: {path}")
                self.assertRegex(mods[0], r'version\s*=\s*"' + re.escape(version) + '"')
                return {name: JeiContract(jar.read(name + ".class"))
                        for name in (SLOT, LAYOUT, CATEGORY, VIEW, DRAWABLE)}
        except (BadZipFile, OSError) as error:
            self.fail(f"JEI {version} fixture incomplete/unreadable ZIP: {path}; {error}; set {env}")

    def test_exactly_one_slot_hook_matches_and_native_draw_reaches_it_including_real_lambdas(self):
        hooks = [method_key(selector(ann)) for ann, _ in annotations(source("JeiRecipeLockSlotMixin"), "Inject")]
        for version in RUNTIMES:
            with self.subTest(version=version):
                slot = self.fixture(version)[SLOT]
                matches = [hook for hook in hooks if hook in slot.methods]
                self.assertEqual([SLOT_TOOLTIP], matches, "The slot tooltip hook must resolve exactly once")
                self.assertEqual(2, slot.methods[SLOT_TOOLTIP][0] & 15, "Expected a private instance tooltip method")
                self.assertEqual(("drawTooltip", DRAW_DESC), slot.method("drawTooltip")[0])
                path = slot.path_to(("drawTooltip", DRAW_DESC), SLOT_TOOLTIP)
                self.assertTrue(path, "Existing target alone is insufficient: native hover must reach it")
                self.assertEqual([("drawTooltip", DRAW_DESC), SLOT_TOOLTIP], path)
                self.assertIn(VIEW, slot.interfaces)
                self.assertIn(("getRole", "()Lmezz/jei/api/recipe/RecipeIngredientRole;"), slot.methods)

    def test_chosen_tail_is_after_native_rich_tooltip_callbacks_not_the_new_ingredient_only_helper(self):
        for version in RUNTIMES:
            with self.subTest(version=version):
                slot = self.fixture(version)[SLOT]
                instructions = list(slot.instructions(SLOT_TOOLTIP))
                callbacks = [pos for pos, op, ref in instructions if op == 185 and ref == RICH_CALLBACK]
                returns = [pos for pos, op, _ in instructions if op == 177]
                self.assertEqual(1, len(callbacks))
                self.assertEqual([instructions[-1][0]], returns, "Single final TAIL after the callback loop")
                self.assertLess(callbacks[0], returns[0])
                ingredient_only = ("addIngredientTooltip", "(" + BUILDER + INGREDIENT + ")V")
                self.assertTrue(slot.path_to(SLOT_TOOLTIP, ingredient_only))
                self.assertNotIn(RICH_CALLBACK, slot.references(ingredient_only))

    def test_layout_descriptors_shadows_and_category_invoke_are_valid_in_every_runtime(self):
        text = source("JeiRecipeLockLayoutMixin")
        operation, _ = next(annotations(text, "WrapOperation"))
        selected = re.search(r'method\s*=\s*(\{[^}]+\}|"[^"]+")', operation).group(1)
        methods = re.findall(r'"([^"]+)"', selected)
        self.assertEqual(CATEGORY_TARGET, re.search(r'target\s*=\s*"([^"]+)"', operation).group(1))
        shadows = {name: "()" + descriptor(kind, imports_for(text)) for kind, name in re.findall(
            r"@Shadow\s+public abstract (\S+) (\w+)\(\);", text)}
        self.assertEqual({"getRecipeCategory": "()L" + CATEGORY + ";", "getRecipe": "()Ljava/lang/Object;"}, shadows)
        for version in RUNTIMES:
            with self.subTest(version=version):
                contracts = self.fixture(version)
                layout, category = contracts[LAYOUT], contracts[CATEGORY]
                draw = ("drawOverlays", DRAW_DESC)
                for name, desc in shadows.items():
                    self.assertEqual((name, desc), layout.method(name)[0])
                    self.assertEqual(1, layout.methods[(name, desc)][0] & 15, "Public instance shadow")
                target = (CATEGORY,) + CATEGORY_TOOLTIP
                hits = [key for key in layout.methods if key[0] in methods
                        for _, ref in layout.calls(key) if ref == target]
                self.assertEqual(1, len(hits), "The background hook must match one category call")
                self.assertTrue(layout.path_to(draw, hits[0]), "The visible hover must reach the hooked call")
                self.assertIn((DRAWABLE, "drawTooltip", DRAW_DESC), layout.references(draw))
                self.assertEqual(1, category.methods[CATEGORY_TOOLTIP][0] & 15)
                registry_name = ("getRegistryName", "(Ljava/lang/Object;)Lnet/minecraft/resources/Identifier;")
                self.assertEqual(1, category.methods[registry_name][0] & 15)
                self.assertIn(("drawTooltip", DRAW_DESC), contracts[DRAWABLE].methods)
                self.assertIn(("getRole", "()Lmezz/jei/api/recipe/RecipeIngredientRole;"), contracts[VIEW].methods)


if __name__ == "__main__":
    unittest.main()
