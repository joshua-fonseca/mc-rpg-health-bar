# RPG Health Bar

> **Disclaimer:** this mod is fully vibe-coded, built with the Claude Code CLI to get more hands-on experience with it.

<img src="docs/images/icon.png" alt="RPG Health Bar icon" width="96" align="right">

A highly customizable, client-side GUI mod. Replaces the vanilla hearts with an RPG-style health bar, and adds similar mana bars when [Iron's Spells 'n Spellbooks](https://modrinth.com/mod/irons-spells-n-spellbooks), [Confluence: Otherworld](https://modrinth.com/mod/confluence) or [Ars Nouveau](https://modrinth.com/mod/ars-nouveau) is installed.

This is the **1.20.1 (Forge)** branch. The 1.21.1 (NeoForge) version is on [`main`](https://github.com/joshua-fonseca/mc-rpg-health-bar/tree/main).

#### Default: vanilla armor and hunger icons

![The HUD with vanilla armor and hunger icons](docs/images/hud-vanilla-icons.png)

## Features

- **Health bar** the width of the hotbar, with your current and max health on it (`15.5/20`). It goes beyond the vanilla max of 20 for mods that add hearts to the player (`32/40`), following your real max health.
- **Absorption** fills the bar in gold, and the text shows it separately (`15.5+4/20`), added in (`19.5/20`), or as `(+4)` at the bar's right end.
- **Mana bar support:** an overhaul of the mana bars from Iron's Spells 'n Spellbooks, Confluence: Otherworld and Ars Nouveau, in the same style as the health bar, replacing their own.
- **Status colors:** like the vanilla hearts, the health bar turns green-yellow when poisoned, black when withered and light blue when frozen, and the hunger bar turns green with the Hunger effect. On 1.21.1, heart colors added by other mods are followed too.
- **Armor and hunger** as the vanilla icons (default), thin bars, or hidden. Hunger can also be an upright bar beside the hotbar.
- **AppleSkin support:** saturation is outlined in yellow on the hunger bar, and held food's value flashes on it, like AppleSkin's preview on the icons.
- **Thirst Was Taken 2 support:** thirst as its droplet icons (default), a blue bar above hunger, an upright bar beside the hotbar, or hidden.

<details>
<summary><b>Customization</b> (click to expand)</summary>

- **Half-size bars:** health, mana and the XP bar can each be full or half width.
- **Move the HUD** by dragging it: the whole set, including the XP bar and level, or each piece (armor, hunger, thirst, health, each mana bar, XP bar, air bubbles, mount health) on its own, or several at once by dragging a box over them. It stays in place when you change the window size or GUI scale.
- **Item name height:** drag the held item's name up or down. It starts at vanilla's height, which leaves room for mods that add hotbars.
- **Air bubbles and mount health** can be dragged anywhere (**Mount View** in the HUD Editor shows mount health, and the horse's jump bar in place of the XP bar, which it shares its spot and width with). By default the bubbles sit above hunger and mount health's rows stack upward, like vanilla; with **Below**, the bubbles start under hunger and the rows stack downward, for layouts with health or mana above hunger.
- **Text position:** the numbers on the health and mana bars can sit on the left, right or center, or be turned off.
- **On/off switch:** turn the whole mod off for a fully vanilla HUD, and back on, without losing your settings.
- **Options over your HUD:** the config opens right on your HUD, with every option in a small window you can move, resize, open and close, so you see each change as you make it. Prefer a separate screen? Set **Config type** to **Legacy**: it lists the options beside a preview of the HUD.
- **Everything in game:** changes show on the HUD as you make them, no restart. Save keeps them, and leaving without saving asks first.

</details>

#### Armor and hunger as bars, with absorption

![The HUD with armor and hunger as bars, and absorption](docs/images/hud-bars.png)

#### Status colors: poison and the Hunger effect

![Poisoned health bar and green hunger bar from the Hunger effect](docs/images/status-colors.png)

#### Confluence: Otherworld's mana bar

![Confluence's mana in its own darker blue bar under the health bar, with armor and hunger as bars](docs/images/confluence-mana.png)

#### No mana mod? No mana bar

![Without a mana mod: just the health bar, with the vanilla armor and hunger icons](docs/images/no-mana.png)

#### AppleSkin: saturation and food preview

![With AppleSkin: saturation outlined in yellow on the hunger bar, and the hunger and saturation the held bread would restore flashing after it, then filling when it's eaten](docs/images/appleskin.gif)

#### Iron's Spells: what spell cost preview looks like

![Choosing a spell in Iron's spell wheel shows the mana it costs on the mana bar, then casting it uses that mana](docs/images/spell-cast.gif)

## Settings

Open them from **Mods → RPG Health Bar → Config** (the Mods button is also in the pause menu). This opens the HUD Editor. Click **RPG Health Bar Config** at the top left to open or close the window with the options, and drag it to move it. Drag its right or bottom edge, or the corner, to resize it. After a few seconds without the mouse on it, it turns see-through, so you can see the HUD behind it. Hover over an option's button to see what each value does.

Changes show on the HUD right away. **Save** keeps everything, **Cancel** puts it back, and Esc asks whether to save if you changed anything. **Reset** puts the HUD back above the hotbar with its usual sizes and item name height, and **Reset to Defaults**, at the end of the options, resets the options too. It asks first, then saves right away, so **Cancel** can't undo it.

With **Config type** on **Legacy**, a screen of options opens instead, with the HUD Editor and the item name's height on pages of their own.

Defaults are in bold:

| Category | Option | Values |
|---|---|---|
|  | Mod state | **Enabled**, Disabled (a fully vanilla HUD; your settings are kept) |
|  | Config type | **New** (the HUD Editor, with the options in a window over it), Legacy (a screen of options with a preview, and the HUD Editor on its own page) |
|  | Edit mode | **Simple** (preset widths), Advanced (every bar's width and the vertical bars' heights are set by dragging their ends in the HUD Editor, instead of with the width options) |
| **Armor + Hunger** | Armor | **Default** (armor icons, or another mod's armor display), Bar, Hidden |
|  | Hunger | **Default** (hunger icons, or another mod's hunger display), Bar, Vertical (an upright bar beside the hotbar), Hidden |
|  | Thirst (only with Thirst Was Taken 2) | **Default** (its droplet icons, above hunger), Bar (above the hunger bar), Vertical (an upright bar beside the hotbar), Hidden |
|  | Armor / Hunger / Thirst Bar Width (Advanced only, with it on Bar) | Drag either end of the bar in the HUD Editor (**90**, just under half the hotbar's width) |
|  | Hunger / Thirst Bar Height (Advanced only, with it on Vertical) | Drag the top of the bar in the HUD Editor (**33**, one and a half times the hotbar's height) |
|  | Air Bubbles/Mount HP | **Above** (bubbles above hunger, mount health stacks upward), Below (bubbles under hunger, stacks downward) |
| **Health** | Health Units | **HP** (20 for a full vanilla bar), Hearts (10) |
|  | Absorption | **Separate** (`16+4/20`), Combined (`20/20`), Separate v2 (`16/20`, with `(+4)` at the bar's right end) |
|  | HP Text | **Left**, Right, Center, Off |
|  | Health Bar Width | **Full**, Half |
| **Mana** (only with Iron's Spells, Confluence or Ars Nouveau installed) | Iron's Mana Text (only with Iron's Spells) | **Left**, Right, Center, Off |
|  | Iron's Mana Bar Width (only with Iron's Spells) | **Full**, Half |
|  | Confluence Mana Text (only with Confluence) | **Left**, Right, Center, Off |
|  | Confluence Mana Bar Width (only with Confluence) | **Full**, Half |
|  | Ars Mana Text (only with Ars Nouveau) | **Left**, Right, Center, Off |
|  | Ars Mana Bar Width (only with Ars Nouveau) | **Full**, Half |
|  | Ars Mana Bubbles (only with Ars Nouveau) | **On** (bubbles rise through the bar, like on Ars's own), Off |
| **XP Bar/Mount Jump Bar** | XP Bar | **Shown**, Level Only (just the level number, where it would be on the bar), Hidden (no XP bar or level). The jump bar still shows while riding |
|  | Level Text (greyed out with XP Bar on Hidden) | **Center**, Left, Right |
|  | XP Bar Width | **Full** (18 cells, like vanilla), Half (9 cells). In Advanced mode the XP bar is resized a cell at a time, its fill stretched over its length |
| **In the HUD Editor** | The HUD | Drag the whole HUD (**Move: All**), or just some pieces (**Move: Multi-select**): drag a single piece, or click and drag a box over several to select them, then drag any of them to move them together. The arrow keys nudge them. In Advanced edit mode, drag a bar's ends (a vertical bar's top) to resize it. **Above the hotbar**, Reset puts it back |
|  | The held item's name | Drag it up or down: **vanilla's height**, or anywhere from right above the hotbar up. It never goes onto the HUD. In Legacy, the **Item Name...** page sets it with a slider |

#### The config: your HUD, with the options in a window

![The config: the HUD Editor, with the options in an open window at the top left, and the HUD above the hotbar](docs/images/config.png)

#### The window closed, as it first opens

![The same screen with the window closed: just a thin bar with a menu icon, "RPG Health Bar Config" and an arrow that shows it opens](docs/images/config-closed.png)

#### Moving the whole HUD

![Dragging the whole HUD away from the hotbar](docs/images/move-hud.png)

#### Moving some of the pieces

![Move set to Multi-select: the health bar moved up on its own, and a box dragged over the hunger, thirst and air bubbles to select them](docs/images/move-pieces.png)

#### Setting the item name height

![Dragging the held item's name down to right above the hotbar, under a HUD that was moved up](docs/images/item-name.png)

#### Advanced mode: resizing bars

![Advanced mode: the armor, health and XP bars shortened from their right ends, the mana bar from its left, the hunger bar made longer, and the vertical thirst bar made taller](docs/images/resize-bars.png)

#### The Legacy config type

![The Legacy config screen in Advanced mode: options on the right, with Edit in HUD Editor buttons for the widths, and on the left the preview of the HUD, the Item Name and HUD Editor buttons, and the hovered option's description](docs/images/advanced-settings.png)

#### Example layout: health and mana in the top-left

![Another layout: health and mana in the top-left corner, armor and hunger just above the XP bar](docs/images/layout-top-left.png)

Settings are stored in `config/rpghealthbar-client.toml`.

## Compatibility

| | Mana bar color | 1.21.1 (NeoForge) | 1.20.1 (Forge) |
|---|---|---|---|
| **Mod loader** | | NeoForge 21.1.1+ | Forge 47.0.0+ |
| **Iron's Spells 'n Spellbooks** (optional) | Blue | 3.4.0+ | 1.1.5+ (spell cost preview: 3.1.4+) |
| **Confluence: Otherworld** (optional) | Dark blue | 1.1.4+ | 1.2.9+ |
| **Ars Nouveau** (optional) | Purple | 5.8.2+ | 4.2.4+ |
| **AppleSkin** (optional) | | 3.0.4+ | 2.5.0+ |
| **Thirst Was Taken 2** (optional) | | 1.1.0+ | 1.5.0+ |
| **Double Hotbar** (optional) | | Any ([Double Hotbar NeoForge](https://www.curseforge.com/projects/1563792), unofficial port by \_retrospective\_) | 1.3.2.1+ ([Double Hotbar](https://www.curseforge.com/minecraft/mc-mods/double-hotbar) by sidezbros) |

- Client-side only: servers don't need it, and it works on servers that don't have it.
- [Iron's Spells 'n Spellbooks](https://www.curseforge.com/projects/855414) by Iron431 and Lab3: optional. When it's installed you get the mana bar and the spell cost preview, and Iron's own mana bar is hidden.
- [AppleSkin](https://www.curseforge.com/minecraft/mc-mods/appleskin) by squeek502: optional. When it's installed, saturation is outlined in yellow on the hunger bar and held food's value flashes on it; with the vanilla hunger icons, AppleSkin's own overlays move with them.
- [Confluence: Otherworld](https://www.curseforge.com/minecraft/mc-mods/confluence): optional. When it's installed its mana gets its own darker blue bar, below Iron's when both are installed; with Confluence's convertIronsSpellMana on (1.21.1 only: Confluence's Forge build doesn't use it), Iron's spells use Confluence's mana, so only that bar shows, with the spell cost preview. Confluence's own health and mana displays are hidden while this mod is on (in soul mode its soul display stays); with Armor or Hunger on Default, Confluence's own armor and hunger displays show, if they're on in its config. They move with the HUD, like vanilla's. On 1.20.1, Confluence needs a PortLib version that matches it; see Confluence's page.
- [Ars Nouveau](https://www.curseforge.com/minecraft/mc-mods/ars-nouveau) by baileyholl: optional. When it's installed, Ars Nouveau's mana gets its own purple bar, like its own, below the other mana bars, and Ars's own mana bar is hidden. Ars Nouveau and Iron's Spells don't share mana, even with both installed, so each keeps its own bar. With Confluence's convertArsNouveauMana on (1.21.1 only), Ars's spells use Confluence's mana, so Ars's bar isn't shown.
- [Thirst Was Taken 2](https://www.curseforge.com/minecraft/mc-mods/thirst-was-taken-2) by whoisnighter: optional. When it's installed, the **Thirst** option picks how thirst shows, and its icons move with the HUD. The bar recolors with Parched and Upset Stomach, outlines quenched with AppleSkin (unless its quenched overlay is off), and isn't shown while riding. The original Thirst Was Taken is a different mod and isn't supported.
- Double Hotbar: compatible with [Double Hotbar](https://www.curseforge.com/minecraft/mc-mods/double-hotbar) by sidezbros on 1.20.1, and its unofficial NeoForge port, [Double Hotbar NeoForge](https://www.curseforge.com/projects/1563792) by \_retrospective\_, on 1.21.1. Open the config and drag the HUD up above the second hotbar once; the bars, XP bar and level move together and stay there, and the item name stays above them.
- Works with other mods that draw near the hotbar the same way: drag the HUD, or just the pieces in the way, clear of them.
- Air bubbles and mount health stay vanilla; mount health takes hunger's place until you drag it elsewhere.
- **Texture packs:** armor and hunger on Default use your pack's icons, and the hotbar, XP bar, air bubbles and mount health stay vanilla, so packs restyle them. The health and mana bars, and armor and hunger as bars, are drawn by the mod and don't change with a pack.

## Development

Requires Java 17. The differences from the 1.21.1 version are listed below.

```sh
./gradlew build      # builds the jar into build/libs/
./gradlew runClient  # launches a dev Minecraft client with the mod loaded
./gradlew runClient -PwithIronsSpells  # same, plus Iron's Spells and its dependencies
./gradlew runClient -PwithAppleSkin    # same, plus AppleSkin (the flags can be combined)
./gradlew runClient -Pforge_version=47.0.0  # run (or compile) on another Forge version
./gradlew runClient -PwithIronsSpells -PironsRuntime=io.redspace.ironsspellbooks:irons_spellbooks:1.20.1-1.1.5  # run another Iron's version
# Iron's 3.15 and newer moved to the io.redspace group and need Iron's Lib and newer dependencies:
./gradlew runClient -PwithIronsSpells -PwithIronsLib -PironsRuntime=io.redspace:irons_spellbooks:1.20.1-3.16.3 \
    -Pirons_lib_version=1.20.1-2.3.0 -Pcurios_version=5.14.1+1.20.1 -Pgeckolib_version=4.8.2
./gradlew runClient -PwithConfluence -PportlibJar=/path/to/MesdagPortLib.jar  # plus Confluence: Otherworld (needs PortLib, from CurseForge)
# Confluence 1.2.11's bundled ParticleStorm 1.5.0 can crash while resources load on several threads
# ("DescriptionMaterial.list is null"); loading them on one thread avoids it:
JAVA_TOOL_OPTIONS=-Dmax.bg.threads=1 ./gradlew runClient -PwithConfluence -PportlibJar=/path/to/MesdagPortLib.jar
./gradlew runClient -PwithArsNouveau   # plus Ars Nouveau and its dependencies
```

### Differences from the 1.21.1 version

- Forge 1.20.1 has no GUI layers: the mod hooks Forge's GUI overlays instead, and draws the XP bar itself (with vanilla's texture, so resource packs still apply) so the level can sit on the bar; vanilla draws both in one overlay.
- AppleSkin 2.5 draws its overlays inside the food overlay's events rather than in overlays of its own, so they're moved and hidden along with the food icons.
- Forge 1.20.1 has no event for other mods' heart types, so the health bar only follows the vanilla ones (poison, wither, freezing).
- Forge 1.20.1 writes a config file on every change and reloads it on another thread, which can undo a change made right after another. Saved positions are applied in memory at once and written one value per tick.

## License

[MIT](LICENSE)
