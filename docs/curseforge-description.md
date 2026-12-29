![The HUD with vanilla armor and hunger icons](https://raw.githubusercontent.com/joshua-fonseca/mc-rpg-health-bar/main/docs/images/hud-vanilla-icons.png)

My original plan was to only replace the vanilla hearts with an RPG-style health bar and add a similar mana bar when Iron's Spells 'n Spellbooks is installed, but now this has turned into a full-blown GUI customization mod, optionally supporting now various magic mods with the goal of looking not too far from Vanilla.

**Compatible with: Iron's, Confluence, or Ars**

***

## Features

*   **Health bar** that goes beyond the vanilla max of 20 for mods that increase max health (`32/40`).
*   **Absorption** fills the health bar in yellow, and the text shows it separately (`15.5+4/20`), added in (`19.5/20`), or as `(+4)` at the bar's right end.
*   **Mana bar support:** Supports appropriately colored mana bars (depends on magic mod) in the same style as the health bar.
*   **Status colors:** the health bar changes when poisoned, withered or frozen. The hunger bar changes with the Hunger effect. On 1.21.1, heart colors added by other mods are followed too.
*   **Armor and hunger** can be the vanilla icons (default), thin bars, or hidden. Hunger can also be an upright bar beside the hotbar.
*   **AppleSkin support:** saturation is outlined in yellow on the hunger bar, and held food's value flashes on it, like AppleSkin's preview on the icons.
*   **Thirst Was Taken 2 support:** thirst as its droplet icons (default), a blue bar above hunger, an upright bar beside the hotbar, or hidden.
*   **Heavy customization:** move individual pieces of the HUD wherever you like, and more, explained further down this page.

#### Armor and hunger as bars, with absorption

![The HUD with armor and hunger as bars, and absorption](https://raw.githubusercontent.com/joshua-fonseca/mc-rpg-health-bar/main/docs/images/hud-bars.png)

#### Status colors: poison and the Hunger effect

![Poisoned health bar and green hunger bar from the Hunger effect](https://raw.githubusercontent.com/joshua-fonseca/mc-rpg-health-bar/main/docs/images/status-colors.png)

#### Confluence: Otherworld's mana bar

![Confluence's mana in its own darker blue bar under the health bar, with armor and hunger as bars](https://raw.githubusercontent.com/joshua-fonseca/mc-rpg-health-bar/main/docs/images/confluence-mana.png)

#### No mana mod? No mana bar

![Without a mana mod: just the health bar, with the vanilla armor and hunger icons](https://raw.githubusercontent.com/joshua-fonseca/mc-rpg-health-bar/main/docs/images/no-mana.png)

#### AppleSkin: saturation and food preview

![With AppleSkin: saturation outlined in yellow on the hunger bar, and the hunger and saturation the held bread would restore flashing after it, then filling when it's eaten](https://raw.githubusercontent.com/joshua-fonseca/mc-rpg-health-bar/main/docs/images/appleskin.gif)

## Compatibility

|                                                         | Mana bar color | 1.21.1 (NeoForge)                                                                                                                                                | 1.20.1 (Forge)                                                                                                                                |
| ------------------------------------------------------- | -------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------- | --------------------------------------------------------------------------------------------------------------------------------------------- |
| <strong>Mod loader</strong>                             |                | NeoForge 21.1.1+                                                                                                                                                 | Forge 47.0.0+                                                                                                                                 |
| <strong>Iron's Spells 'n Spellbooks</strong> (optional) | Blue           | 3.4.0+                                                                                                                                                           | 1.1.5+ (spell cost preview: 3.1.4+)                                                                                                           |
| <strong>Confluence: Otherworld</strong> (optional)      | Dark blue      | 1.1.4+                                                                                                                                                           | 1.2.9+                                                                                                                                        |
| <strong>Ars Nouveau</strong> (optional)                 | Purple         | 5.8.2+                                                                                                                                                           | 4.2.4+                                                                                                                                        |
| <strong>AppleSkin</strong> (optional)                   |                | 3.0.4+                                                                                                                                                           | 2.5.0+                                                                                                                                        |
| <strong>Thirst Was Taken 2</strong> (optional)          |                | 1.1.0+                                                                                                                                                           | 1.5.0+                                                                                                                                        |
| <strong>Double Hotbar</strong> (optional)               |                | Any (<a href="https://www.curseforge.com/projects/1563792" target="_blank" rel="nofollow">Double Hotbar NeoForge</a>, unofficial port by <em>retrospective</em>) | 1.3.2.1+ (<a href="https://www.curseforge.com/minecraft/mc-mods/double-hotbar" target="_blank" rel="nofollow">Double Hotbar</a> by sidezbros) |

*   **Client-side only:** servers don't need it, and it works on servers that don't have it.
*   Works with other mods that draw near the hotbar the same way: simply drag the HUD above them.
*   Air bubbles and mount health stay vanilla; mount health takes hunger's place until you drag it elsewhere.
*   **Texture packs:** armor and hunger on Default use your pack's icons, and the hotbar, XP bar, air bubbles and mount health stay vanilla, so packs restyle them. The health and mana bars, and armor and hunger as bars, are drawn by the mod and don't change with a pack.

#### Iron's Spells: what spell cost preview looks like (honestly you aren't missing much)

Selecting a spell via spell wheel, the mana bar blinks according to how much mana that spell costs.

![Choosing a spell in Iron's spell wheel shows the mana it costs on the mana bar, then casting it uses that mana](https://raw.githubusercontent.com/joshua-fonseca/mc-rpg-health-bar/main/docs/images/spell-cast.gif)

#### Compatibility for those using multiple magic mods together and want unified mana

| Magic mods                           | 1.21.1 (NeoForge)                                                            | 1.20.1 (Forge) |
| ------------------------------------ | ---------------------------------------------------------------------------- | -------------- |
| <strong>Iron's + Confluence</strong> | Supported. Turn on <code>convertIronsSpellMana</code> in Confluence's config | Unsupported    |
| <strong>Iron's + Ars</strong>        | Unsupported                                                                  | Unsupported    |
| <strong>Confluence + Ars</strong>    | Supported. Turn on <code>convertArsNouveauMana</code> in Confluence's config | Unsupported    |

**Note:** I'm aware compatibility mods exist to have unified mana, but there are too many variations of them, so RPG Health Bar will not support them. Also Magic mods are only tested in pairs, so using more than two at a time may behave unexpectedly.

## Settings

#### Customization:

*   **Move the HUD** by dragging it: can either move the whole set, or each piece (armor, hunger, thirst, health, each mana bar, XP bar, air bubbles, mount health) on its own, or several at once by dragging a box over them. It stays in place when you change the window size or GUI scale.
*   **Customize the bar sizes:**
    *   **Simple edit mode:** Comes with preset sizes for you to choose from (Full or half)
    *   **Advanced edit mode:** For users who want even more customization, you can set every bar to any width, and vertical hunger and thirst bars to any height, by dragging their ends in the HUD Editor.
*   **Customize the text labels on the bars:**
    * For health and mana you can put their labels in the center or at either end, or hide it.
    * For the XP bar you can put the level number in the center or at either end, show **just the level number**, or hide the XP bar entirely.
*   **Item name height:** drag the held item's name up or down. It starts at vanilla's height, which leaves room for mods that add hotbars.
*   **Air bubbles and mount health** can be dragged anywhere (**Mount View** in the HUD Editor shows mount health, and the horse's jump bar, which shares its spot and width with the XP bar). By default the bubbles sit above hunger and mount health's rows stack upward, like vanilla; with **Below**, the bubbles start under hunger and the rows stack downward, for layouts with health or mana above hunger.
*   **On/off switch:** turn the whole mod off for a fully vanilla HUD, and back on, without losing your settings.
*   **Options over your HUD:** the config opens right on your HUD, with every option in a small window you can move, resize, open and close, so you see each change as you make it. Prefer a separate screen? Set **Config type** to **Legacy**: it lists the options beside a preview of the HUD.
*   **Everything in game:** changes show on the HUD as you make them, no restart. Save keeps them, and leaving without saving asks first.

#### The config: your HUD, with the options in a window

![The config: the HUD Editor, with the options in an open window at the top left, and the HUD above the hotbar](https://raw.githubusercontent.com/joshua-fonseca/mc-rpg-health-bar/main/docs/images/config.png)

#### The window closed, as it first opens

![The same screen with the window closed: just a thin bar with a menu icon, "RPG Health Bar Config" and an arrow that shows it opens](https://raw.githubusercontent.com/joshua-fonseca/mc-rpg-health-bar/main/docs/images/config-closed.png)

#### Moving the whole HUD

![Dragging the whole HUD away from the hotbar](https://raw.githubusercontent.com/joshua-fonseca/mc-rpg-health-bar/main/docs/images/move-hud.png)

#### Moving some of the pieces

![Move set to Multi-select: the health bar moved up on its own, and a box dragged over the hunger, thirst and air bubbles to select them](https://raw.githubusercontent.com/joshua-fonseca/mc-rpg-health-bar/main/docs/images/move-pieces.png)

#### Setting the item name height

![Dragging the held item's name down to right above the hotbar, under a HUD that was moved up](https://raw.githubusercontent.com/joshua-fonseca/mc-rpg-health-bar/main/docs/images/item-name.png)

#### Advanced mode: resizing bars

![Advanced mode: the armor, health and XP bars shortened from their right ends, the mana bar from its left, the hunger bar made longer, and the vertical thirst bar made taller](https://raw.githubusercontent.com/joshua-fonseca/mc-rpg-health-bar/main/docs/images/resize-bars.png)

#### The Legacy config type

![The Legacy config screen in Advanced mode: options on the right, with Edit in HUD Editor buttons for the widths, and on the left the preview of the HUD, the Item Name and HUD Editor buttons, and the hovered option's description](https://raw.githubusercontent.com/joshua-fonseca/mc-rpg-health-bar/main/docs/images/advanced-settings.png)

#### Example layout: health and mana in the top-left

![Another layout: health and mana in the top-left corner, armor and hunger just above the XP bar](https://raw.githubusercontent.com/joshua-fonseca/mc-rpg-health-bar/main/docs/images/layout-top-left.png)

#### I will not judge you for your layouts even if it looks like this:

![Four chaotic layouts in a collage: bars stretched and scattered across the screen at odd widths and heights](https://raw.githubusercontent.com/joshua-fonseca/mc-rpg-health-bar/main/docs/images/layout-chaos.png)
