"""Paints all textures of the mod, and writes its models, recipes, goals, loot tables, tags and texts.

    python -m pip install numpy pillow
    python scripts/make_resources.py

Everything is made in a temporary folder first. So a mistake in one of the scripts leaves the mod as it was."""
import importlib, json, os, shutil, tempfile
from concurrent.futures import ProcessPoolExecutor
from folders import JAVA, RESOURCES, text_file

PAINTERS = ('menus', 'magic', 'ritual', 'games', 'blocks', 'more', 'chest', 'guide', 'pouch', 'goals', 'dark', 'night', 'haunted', 'portable', 'logo')
# these folders are emptied, so that nothing old stays behind
GENERATED = ('assets/quinta/blockstates', 'assets/quinta/font', 'assets/quinta/lang', 'assets/quinta/models', 'assets/quinta/textures',
             'data/forge', 'data/minecraft', 'data/quinta/advancements', 'data/quinta/loot_tables', 'data/quinta/recipes', 'data/quinta/tags', 'data/quinta/worldgen')


def paint(name, assets):
    importlib.import_module(name).export(assets)


def make(new):
    """Makes all resources in the folder called new."""
    assets = os.path.join(new, 'assets', 'quinta', '')
    for folder in ('textures/block', 'textures/item', 'textures/gui', 'textures/font', 'models/block', 'models/item', 'blockstates', 'font'):
        os.makedirs(assets + folder)
    with ProcessPoolExecutor(min(4, os.cpu_count() or 1)) as pool:
        for job in [pool.submit(paint, name, assets) for name in PAINTERS]:
            job.result()
    import data
    for path, content in data.FILES.items():
        path = os.path.join(new, path + '.json')
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with text_file(path) as file:
            json.dump(content, file, indent=2, ensure_ascii=False)
            file.write('\n')
    return data.missing_texts(JAVA)


if __name__ == '__main__':
    with tempfile.TemporaryDirectory() as new:
        missing = make(new)
        for folder in GENERATED:
            shutil.rmtree(RESOURCES + folder, ignore_errors=True)
        shutil.copytree(new, RESOURCES, dirs_exist_ok=True)
    if missing:
        print('The code asks for texts that data.py does not have:', ', '.join(missing))
    print('Done. The new resources are in', RESOURCES)
