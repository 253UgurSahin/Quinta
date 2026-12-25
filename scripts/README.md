# The scripts behind the pictures

These Python scripts draw every texture and menu of Quinta. They also write the models, recipes, goals, loot tables, tags and texts.

You don't need them to build the mod: the finished files are already in `src/main/resources`.

## Make everything again

You need Python 3.11 or newer.

```bash
python -m pip install numpy pillow
```

```bash
python scripts/make_resources.py
```

**Change the scripts, not the finished files.** The finished files are replaced every time, so changes you made in them get lost. You can still change these by hand:

- `mods.toml` and `pack.mcmeta`: the scripts don't touch them.
- The values of Minecraft's own items, in `src/main/resources/data/quinta/quinta_values/default.json`: the scripts keep them. Only ores are left out, because Fortune would double their value.

## What each script makes

| Script | What it makes |
|---|---|
| `data.py` | recipes, goals, loot tables, tags, all texts and the value of the coins |
| `menus.py` | Exchange Table and Condenser menus |
| `shop.py` | Alchemist's Furnace and Market Stall menus |
| `magic.py` | Light Collector menu, and the parts that several menus share |
| `ritual.py` | the grimoire with the rituals, the Servant of Bone and the Blood Moon |
| `night.py` | the bosses, the Nosferatu, the Night Trader, the lenses, the Quint Vessel and the Soul Collector |
| `haunted.py` | the crypt and the chapel, and where the world puts them |
| `guide.py` | the Book of Quint |
| `pouch.py` | the five pouches |
| `chest.py` | the five chests and their menus |
| `games.py` | the Roulette Table and the One-Armed Skeleton |
| `blocks.py` | Exchange Table, Condenser, Light Collectors, Quintium, Quint Core and Shifting Stone |
| `more.py` | candles, Alchemist's Furnace, Market Stall, decoration, Mending Charm and coins |
| `dark.py`, `portable.py` | Soul, Dark Core, Ritual Dagger and Portable Exchange Table |
| `goals.py`, `logo.py` | the background of the goals and the logo |
| `grim.py`, `props.py`, `letters.py` | what the painters share: wood, leather and parchment, ornaments, and the old letters |
| `preview.py`, `mock.py`, `folders.py` | helpers for the previews and the folders |

## Look at your changes first

Most painters can show a preview without starting the game. For example:

```bash
python scripts/chest.py
```

The pictures are saved in `scripts/out`. Build the mod once before you do this, because the previews also show a few of Minecraft's own textures.
