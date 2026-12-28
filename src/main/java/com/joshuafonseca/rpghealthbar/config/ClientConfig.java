package com.joshuafonseca.rpghealthbar.config;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.electronwill.nightconfig.core.file.FileWatcher;
import com.joshuafonseca.rpghealthbar.RpgHealthBar;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.locks.LockSupport;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.config.ConfigTracker;
import net.minecraftforge.fml.config.ModConfig;

/** Stored in config/rpghealthbar-client.toml. Values are read every frame, so changes apply immediately. */
public final class ClientConfig {
    /**
     * Position values waiting to be written, applied in memory straight away. On Forge 1.20.1 every
     * {@code set} writes the file and Forge then reloads it on another thread, so a reload landing
     * between two quick sets undoes the earlier one. Writing one value per tick ({@link #writePending})
     * lets each reload finish first.
     */
    private static final Map<ForgeConfigSpec.ConfigValue<?>, Object> PENDING = new LinkedHashMap<>();
    /**
     * What each value changed since the file last settled should be. Changes made at once, like Reset
     * to Defaults, can still be undone by such a reload; once the writes stop, any that were are
     * written again.
     */
    private static final Map<ForgeConfigSpec.ConfigValue<?>, Object> EXPECTED = new LinkedHashMap<>();
    /** How many client ticks after the last write the reloads are taken to be done. */
    private static final int SETTLE_TICKS = 20;
    private static int ticksToSettle;
    /** How long a running reload is given to finish when the game closes; they take milliseconds. */
    private static final long RELOAD_WAIT_NANOS = 100_000_000L;
    /** Whether a change a reload undid is being written again, and how often that has finished. */
    private static boolean repairing;
    private static int repairs;

    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    public static final ForgeConfigSpec.BooleanValue ENABLED = BUILDER
            .comment("Turns the mod on or off. Off, the HUD is fully vanilla (including Iron's own mana bar); the other settings are kept.")
            .translation("rpghealthbar.config.enabled")
            .define("enabled", true);

    public static final ForgeConfigSpec.EnumValue<ConfigType> CONFIG_TYPE = BUILDER
            .comment("What the mod's Config button opens. NEW: the HUD Editor, with every option in a window over it. LEGACY: a screen of options, with the HUD Editor as a page of its own.")
            .translation("rpghealthbar.config.configType")
            .defineEnum("configType", ConfigType.NEW);

    public static final ForgeConfigSpec.BooleanValue SHOW_PREVIEW = BUILDER
            .comment("Whether the Legacy config screen shows a preview of the HUD beside its options. Set with the eye button by the screen's title.")
            .translation("rpghealthbar.config.preview")
            .define("showPreview", false);

    public static final ForgeConfigSpec.EnumValue<HalfBarMode> ARMOR_MODE = BUILDER
            .comment("How armor is shown: VANILLA (shown as Default: the armor icons, or another mod's armor display), BAR (white bar above the health bar) or HIDDEN.")
            .translation("rpghealthbar.config.armorMode")
            .defineEnum("armorMode", HalfBarMode.VANILLA, HalfBarMode.VANILLA, HalfBarMode.BAR, HalfBarMode.HIDDEN);

    public static final ForgeConfigSpec.EnumValue<HalfBarMode> HUNGER_MODE = BUILDER
            .comment("How hunger is shown: VANILLA (shown as Default: the hunger icons, or another mod's hunger display), BAR (orange bar above the health bar), VERTICAL (upright orange bar beside the hotbar) or HIDDEN.")
            .translation("rpghealthbar.config.hungerMode")
            .defineEnum("hungerMode", HalfBarMode.VANILLA);

    public static final ForgeConfigSpec.EnumValue<ThirstMode> THIRST_MODE = BUILDER
            .comment("How Thirst Was Taken 2's thirst is shown: VANILLA (shown as Default: its droplet icons), BAR (blue bar above the hunger bar), VERTICAL (upright blue bar beside the hotbar) or HIDDEN.")
            .translation("rpghealthbar.config.thirstMode")
            .defineEnum("thirstMode", ThirstMode.VANILLA);

    public static final ForgeConfigSpec.EnumValue<AirPosition> AIR_POSITION = BUILDER
            .comment("ABOVE: the air bubbles start above hunger and mount health rows stack upward, like vanilla. BELOW: the air bubbles start under hunger and the rows stack downward, the first ten hearts on top.")
            .translation("rpghealthbar.config.airPosition")
            .defineEnum("airPosition", AirPosition.ABOVE);

    public static final ForgeConfigSpec.EnumValue<HealthUnit> HEALTH_UNIT = BUILDER
            .comment("Unit for the numbers on the health bar: HP (20 for a full vanilla bar) or HEARTS (HP / 2, so 10).")
            .translation("rpghealthbar.config.healthUnit")
            .defineEnum("healthUnit", HealthUnit.HP);

    public static final ForgeConfigSpec.EnumValue<AbsorptionDisplay> ABSORPTION_DISPLAY = BUILDER
            .comment("How absorption is written on the health bar: SEPARATE (16+4/20), COMBINED (20/20) or SEPARATE_RIGHT (16/20, with (+4) at the bar's right end).")
            .translation("rpghealthbar.config.absorptionDisplay")
            .defineEnum("absorptionDisplay", AbsorptionDisplay.SEPARATE);

    public static final ForgeConfigSpec.EnumValue<BarText> HEALTH_TEXT = BUILDER
            .comment("Where the numbers go on the health bar: LEFT, RIGHT, CENTER or OFF.")
            .translation("rpghealthbar.config.healthText")
            .defineEnum("healthText", BarText.LEFT);

    public static final ForgeConfigSpec.EnumValue<BarText> MANA_TEXT = BUILDER
            .comment("Where the numbers go on Iron's mana bar: LEFT, RIGHT, CENTER or OFF.")
            .translation("rpghealthbar.config.manaText")
            .defineEnum("manaText", BarText.LEFT);

    // Before healthText and manaText: whether the numbers were shown. False still turns them off,
    // until the text is set in the config screen.
    public static final ForgeConfigSpec.BooleanValue SHOW_HEALTH_TEXT = BUILDER
            .comment("Replaced by healthText; false turns the numbers off, as before.")
            .define("showHealthText", true);

    public static final ForgeConfigSpec.BooleanValue SHOW_MANA_TEXT = BUILDER
            .comment("Replaced by manaText; false turns the numbers off, as before.")
            .define("showManaText", true);

    public static final ForgeConfigSpec.EnumValue<BarSize> HEALTH_SIZE = BUILDER
            .comment("Width of the health bar: FULL (as wide as the hotbar) or HALF (like the armor and hunger bars).")
            .translation("rpghealthbar.config.healthSize")
            .defineEnum("healthSize", BarSize.FULL);

    public static final ForgeConfigSpec.EnumValue<BarSize> MANA_SIZE = BUILDER
            .comment("Width of Iron's mana bar: FULL (as wide as the hotbar) or HALF (like the armor and hunger bars).")
            .translation("rpghealthbar.config.manaSize")
            .defineEnum("manaSize", BarSize.FULL);

    public static final ForgeConfigSpec.EnumValue<LevelText> LEVEL_TEXT = BUILDER
            .comment("Where the XP level's number goes on the XP bar: CENTER (like vanilla), LEFT or RIGHT.")
            .translation("rpghealthbar.config.levelText")
            .defineEnum("levelText", LevelText.CENTER);

    public static final ForgeConfigSpec.EnumValue<XpBarMode> XP_BAR = BUILDER
            .comment("What of the XP bar is shown: SHOWN (the bar and its level number), LEVEL_ONLY (just the number) or HIDDEN. The jump bar still shows while riding.")
            .translation("rpghealthbar.config.xpBar")
            .defineEnum("xpBar", XpBarMode.SHOWN);

    // Before xpBar: whether the XP bar was shown. False still hides it, until XP Bar is set in the
    // config screen.
    public static final ForgeConfigSpec.BooleanValue XP_BAR_SHOWN = BUILDER
            .comment("Replaced by xpBar; false hides the XP bar and level, as before.")
            .define("xpBarShown", true);

    public static final ForgeConfigSpec.EnumValue<BarSize> XP_SIZE = BUILDER
            .comment("Width of the XP bar: FULL (as wide as the hotbar, 18 cells) or HALF (9 cells).")
            .translation("rpghealthbar.config.xpSize")
            .defineEnum("xpSize", BarSize.FULL);

    public static final ForgeConfigSpec.EnumValue<BarText> CONFLUENCE_MANA_TEXT = BUILDER
            .comment("Where the numbers go on Confluence's mana bar: LEFT, RIGHT, CENTER or OFF.")
            .translation("rpghealthbar.config.confluenceManaText")
            .defineEnum("confluenceManaText", BarText.LEFT);

    public static final ForgeConfigSpec.EnumValue<BarSize> CONFLUENCE_MANA_SIZE = BUILDER
            .comment("Width of Confluence's mana bar: FULL (as wide as the hotbar) or HALF (like the armor and hunger bars).")
            .translation("rpghealthbar.config.confluenceManaSize")
            .defineEnum("confluenceManaSize", BarSize.FULL);

    public static final ForgeConfigSpec.EnumValue<BarText> ARS_MANA_TEXT = BUILDER
            .comment("Where the numbers go on Ars's mana bar: LEFT, RIGHT, CENTER or OFF.")
            .translation("rpghealthbar.config.arsManaText")
            .defineEnum("arsManaText", BarText.LEFT);

    public static final ForgeConfigSpec.EnumValue<BarSize> ARS_MANA_SIZE = BUILDER
            .comment("Width of Ars's mana bar: FULL (as wide as the hotbar) or HALF (like the armor and hunger bars).")
            .translation("rpghealthbar.config.arsManaSize")
            .defineEnum("arsManaSize", BarSize.FULL);

    public static final ForgeConfigSpec.BooleanValue ARS_MANA_BUBBLES = BUILDER
            .comment("Whether bubbles rise through Ars's mana bar, like on Ars's own bar.")
            .translation("rpghealthbar.config.arsManaBubbles")
            .define("arsManaBubbles", true);

    public static final ForgeConfigSpec.EnumValue<EditMode> EDIT_MODE = BUILDER
            .comment("SIMPLE: the bars' widths are the presets above (healthSize, manaSize, confluenceManaSize, arsManaSize, xpSize). ADVANCED: the widths and heights below, set by dragging the bars' ends in Config → HUD Editor.")
            .translation("rpghealthbar.config.editMode")
            .defineEnum("editMode", EditMode.SIMPLE);

    // Advanced widths: set in the HUD Editor. 0 keeps the preset, or for the armor, hunger and thirst
    // bars, which have none, their usual width.
    public static final ForgeConfigSpec.IntValue HEALTH_WIDTH = BUILDER
            .comment("Advanced only: width of the health bar in GUI pixels; 0 uses healthSize.")
            .translation("rpghealthbar.config.healthWidth")
            .defineInRange("healthWidth", 0, 0, 10000);

    public static final ForgeConfigSpec.IntValue MANA_WIDTH = BUILDER
            .comment("Advanced only: width of Iron's mana bar in GUI pixels; 0 uses manaSize.")
            .translation("rpghealthbar.config.manaWidth")
            .defineInRange("manaWidth", 0, 0, 10000);

    public static final ForgeConfigSpec.IntValue CONFLUENCE_MANA_WIDTH = BUILDER
            .comment("Advanced only: width of Confluence's mana bar in GUI pixels; 0 uses confluenceManaSize.")
            .translation("rpghealthbar.config.confluenceManaWidth")
            .defineInRange("confluenceManaWidth", 0, 0, 10000);

    public static final ForgeConfigSpec.IntValue ARS_MANA_WIDTH = BUILDER
            .comment("Advanced only: width of Ars's mana bar in GUI pixels; 0 uses arsManaSize.")
            .translation("rpghealthbar.config.arsManaWidth")
            .defineInRange("arsManaWidth", 0, 0, 10000);

    public static final ForgeConfigSpec.IntValue ARMOR_WIDTH = BUILDER
            .comment("Advanced only: width of the armor bar, on Bar, in GUI pixels; 0 keeps the usual 90.")
            .translation("rpghealthbar.config.armorWidth")
            .defineInRange("armorWidth", 0, 0, 10000);

    public static final ForgeConfigSpec.IntValue HUNGER_WIDTH = BUILDER
            .comment("Advanced only: width of the hunger bar, on Bar, in GUI pixels; 0 keeps the usual 90.")
            .translation("rpghealthbar.config.hungerWidth")
            .defineInRange("hungerWidth", 0, 0, 10000);

    public static final ForgeConfigSpec.IntValue THIRST_WIDTH = BUILDER
            .comment("Advanced only: width of the thirst bar, on Bar, in GUI pixels; 0 keeps the usual 90.")
            .translation("rpghealthbar.config.thirstWidth")
            .defineInRange("thirstWidth", 0, 0, 10000);

    public static final ForgeConfigSpec.IntValue XP_CELLS = BUILDER
            .comment("Advanced only: how many cells long the XP bar is (vanilla's has 18); 0 uses xpSize.")
            .translation("rpghealthbar.config.xpCells")
            .defineInRange("xpCells", 0, 0, 1000);

    // How far each bar's left end was dragged out (negative: in), in GUI pixels; applied with the
    // width above, so Simple mode puts the bar back where it was.
    public static final ForgeConfigSpec.IntValue HEALTH_LEFT = BUILDER
            .comment("Advanced only: how far left of its usual spot the health bar starts, from dragging its left end in the HUD Editor.")
            .translation("rpghealthbar.config.healthLeft")
            .defineInRange("healthLeft", 0, -10000, 10000);

    public static final ForgeConfigSpec.IntValue MANA_LEFT = BUILDER
            .comment("Advanced only: how far left of its usual spot Iron's mana bar starts, from dragging its left end in the HUD Editor.")
            .translation("rpghealthbar.config.manaLeft")
            .defineInRange("manaLeft", 0, -10000, 10000);

    public static final ForgeConfigSpec.IntValue CONFLUENCE_MANA_LEFT = BUILDER
            .comment("Advanced only: how far left of its usual spot Confluence's mana bar starts, from dragging its left end in the HUD Editor.")
            .translation("rpghealthbar.config.confluenceManaLeft")
            .defineInRange("confluenceManaLeft", 0, -10000, 10000);

    public static final ForgeConfigSpec.IntValue ARS_MANA_LEFT = BUILDER
            .comment("Advanced only: how far left of its usual spot Ars's mana bar starts, from dragging its left end in the HUD Editor.")
            .translation("rpghealthbar.config.arsManaLeft")
            .defineInRange("arsManaLeft", 0, -10000, 10000);

    public static final ForgeConfigSpec.IntValue ARMOR_LEFT = BUILDER
            .comment("Advanced only: how far left of its usual spot the armor bar starts, on Bar, from dragging its left end in the HUD Editor.")
            .translation("rpghealthbar.config.armorLeft")
            .defineInRange("armorLeft", 0, -10000, 10000);

    public static final ForgeConfigSpec.IntValue HUNGER_LEFT = BUILDER
            .comment("Advanced only: how far left of its usual spot the hunger bar starts, on Bar, from dragging its left end in the HUD Editor.")
            .translation("rpghealthbar.config.hungerLeft")
            .defineInRange("hungerLeft", 0, -10000, 10000);

    public static final ForgeConfigSpec.IntValue THIRST_LEFT = BUILDER
            .comment("Advanced only: how far left of its usual spot the thirst bar starts, on Bar, from dragging its left end in the HUD Editor.")
            .translation("rpghealthbar.config.thirstLeft")
            .defineInRange("thirstLeft", 0, -10000, 10000);

    public static final ForgeConfigSpec.IntValue XP_LEFT = BUILDER
            .comment("Advanced only: how far left of its usual spot the XP bar starts, from dragging its left end in the HUD Editor.")
            .translation("rpghealthbar.config.xpLeft")
            .defineInRange("xpLeft", 0, -10000, 10000);

    public static final ForgeConfigSpec.IntValue HUNGER_VERTICAL_HEIGHT = BUILDER
            .comment("Advanced only: height of the vertical hunger bar in GUI pixels; 0 keeps the usual 33.")
            .translation("rpghealthbar.config.hungerVerticalHeight")
            .defineInRange("hungerVerticalHeight", 0, 0, 10000);

    public static final ForgeConfigSpec.IntValue THIRST_VERTICAL_HEIGHT = BUILDER
            .comment("Advanced only: height of the vertical thirst bar in GUI pixels; 0 keeps the usual 33.")
            .translation("rpghealthbar.config.thirstVerticalHeight")
            .defineInRange("thirstVerticalHeight", 0, 0, 10000);

    public static final int ITEM_NAME_OFFSET_MIN = -50;
    public static final int ITEM_NAME_OFFSET_MAX = 100;

    public static final ForgeConfigSpec.IntValue ITEM_NAME_OFFSET = BUILDER
            .comment("How far up (positive) or down (negative) the held item's name and action bar messages sit from where vanilla puts them, in GUI pixels, when the HUD isn't stacked right above the hotbar. 0 is vanilla's height, which leaves room for mods that draw above the hotbar; lower values bring it down to right above the hotbar.")
            .translation("rpghealthbar.config.itemNameOffset")
            .defineInRange("itemNameOffset", 0, ITEM_NAME_OFFSET_MIN, ITEM_NAME_OFFSET_MAX);

    // Position: set by dragging the HUD in Config → HUD Editor; not meant to be edited by hand.
    // Layout 2 (1.2.1 on): each piece has its own anchor and offset (below).
    // Layout 1 (before): the whole HUD's matching point (e.g. its bottom-center for BOTTOM_CENTER)
    // is placed at the anchor's screen point plus the offset, and each piece is shifted from there.
    // Layout 1 is still read, and saving in HUD Editor switches to layout 2.
    private static final int DEFAULT_OFFSET_X = 0;
    private static final int DEFAULT_OFFSET_Y = -24;

    public static final ForgeConfigSpec.IntValue LAYOUT_VERSION = BUILDER
            .comment("How the HUD position is stored: 1 = one anchor for the whole HUD (anchor, offsetX, offsetY), 2 = an anchor per piece. Set automatically.")
            .translation("rpghealthbar.config.layoutVersion")
            .defineInRange("layoutVersion", 1, 1, 2);

    public static final ForgeConfigSpec.EnumValue<HudAnchor> ANCHOR = BUILDER
            .comment("Layout 1 only: screen spot the HUD position is measured from.")
            .translation("rpghealthbar.config.anchor")
            .defineEnum("anchor", HudAnchor.BOTTOM_CENTER);

    public static final ForgeConfigSpec.IntValue OFFSET_X = BUILDER
            .comment("Layout 1 only: horizontal offset of the HUD from its anchor, in GUI pixels.")
            .translation("rpghealthbar.config.offsetX")
            .defineInRange("offsetX", DEFAULT_OFFSET_X, -10000, 10000);

    public static final ForgeConfigSpec.IntValue OFFSET_Y = BUILDER
            .comment("Layout 1 only: vertical offset of the HUD from its anchor, in GUI pixels.")
            .translation("rpghealthbar.config.offsetY")
            .defineInRange("offsetY", DEFAULT_OFFSET_Y, -10000, 10000);

    /**
     * Layout 2: each piece's anchor, and its shift from its default spot above the hotbar, in GUI
     * pixels, for a screen where the anchor is at the bottom-center; when the screen size changes,
     * the piece keeps its distance from its anchor. Layout 1: only the shifts are used, on top of
     * the whole HUD's position. Set with Config → HUD Editor.
     */
    private static final Map<HudPiece, ForgeConfigSpec.EnumValue<HudAnchor>> PIECE_ANCHORS = new EnumMap<>(HudPiece.class);
    private static final Map<HudPiece, ForgeConfigSpec.IntValue> PIECE_OFFSETS_X = new EnumMap<>(HudPiece.class);
    private static final Map<HudPiece, ForgeConfigSpec.IntValue> PIECE_OFFSETS_Y = new EnumMap<>(HudPiece.class);

    public static final ForgeConfigSpec.BooleanValue ROWS_PLACED = BUILDER
            .comment("Layout 2: whether the air bubbles and mount health have positions of their own. Set automatically; until then they're where hunger is.")
            .translation("rpghealthbar.config.rowsPlaced")
            .define("rowsPlaced", false);

    static {
        for (HudPiece piece : HudPiece.values()) {
            PIECE_ANCHORS.put(piece, BUILDER
                    .comment("Layout 2: screen spot the " + piece.key() + " piece's position is measured from.")
                    .translation("rpghealthbar.config." + piece.key() + "Anchor")
                    .defineEnum(piece.key() + "Anchor", HudAnchor.BOTTOM_CENTER));
            PIECE_OFFSETS_X.put(piece, BUILDER
                    .comment("Horizontal shift of the " + piece.key() + " piece from its default spot, in GUI pixels.")
                    .translation("rpghealthbar.config." + piece.key() + "OffsetX")
                    .defineInRange(piece.key() + "OffsetX", 0, -10000, 10000));
            PIECE_OFFSETS_Y.put(piece, BUILDER
                    .comment("Vertical shift of the " + piece.key() + " piece from its default spot, in GUI pixels.")
                    .translation("rpghealthbar.config." + piece.key() + "OffsetY")
                    .defineInRange(piece.key() + "OffsetY", 0, -10000, 10000));
        }
    }

    public static final ForgeConfigSpec SPEC = BUILDER.build();

    private ClientConfig() {
    }

    public static int layoutVersion() {
        return read(LAYOUT_VERSION);
    }

    /** Where the health bar's numbers go, honoring an Off saved before healthText existed. */
    public static BarText healthText() {
        return read(SHOW_HEALTH_TEXT) ? read(HEALTH_TEXT) : BarText.OFF;
    }

    /** Where Iron's mana bar's numbers go, honoring an Off saved before manaText existed. */
    public static BarText manaText() {
        return read(SHOW_MANA_TEXT) ? read(MANA_TEXT) : BarText.OFF;
    }

    /** What of the XP bar is shown, honoring a Hidden saved before xpBar existed. */
    public static XpBarMode xpBar() {
        return read(XP_BAR_SHOWN) ? read(XP_BAR) : XpBarMode.HIDDEN;
    }

    public static HudAnchor pieceAnchor(HudPiece piece) {
        return read(PIECE_ANCHORS.get(piece));
    }

    public static int pieceOffsetX(HudPiece piece) {
        return read(PIECE_OFFSETS_X.get(piece));
    }

    public static int pieceOffsetY(HudPiece piece) {
        return read(PIECE_OFFSETS_Y.get(piece));
    }

    /** Updates a piece's position; written to the file by {@link #savePositions}. */
    public static void setPiecePosition(HudPiece piece, HudAnchor anchor, int x, int y) {
        queue(PIECE_ANCHORS.get(piece), anchor);
        queue(PIECE_OFFSETS_X.get(piece), x);
        queue(PIECE_OFFSETS_Y.get(piece), y);
    }

    /** Whether the air bubbles and mount health have saved positions of their own, including a change not written yet. */
    public static boolean rowsPlaced() {
        return read(ROWS_PLACED);
    }

    /** Marks the positions as layout 2; they're written to the file over the next few ticks. */
    public static void savePositions() {
        queue(LAYOUT_VERSION, 2);
        queue(ROWS_PLACED, true);
    }

    /**
     * Puts every setting back to its default, as on a fresh install, HUD position and item name
     * height included. Whether the config screen shows the preview, and its type, are kept.
     */
    public static void resetToDefaults() {
        PENDING.clear();
        EXPECTED.clear();
        resetToDefaults(SPEC.getValues());
    }

    private static void resetToDefaults(UnmodifiableConfig values) {
        for (Object value : values.valueMap().values()) {
            if (value instanceof UnmodifiableConfig section) {
                resetToDefaults(section);
            } else if (value instanceof ForgeConfigSpec.ConfigValue<?> configValue && configValue != SHOW_PREVIEW
                    && configValue != CONFIG_TYPE) {
                setDefault(configValue);
            }
        }
    }

    private static <T> void setDefault(ForgeConfigSpec.ConfigValue<T> value) {
        set(value, value.getDefault());
    }

    /** Updates a value; Forge writes the config file on every change. */
    public static <T> void set(ForgeConfigSpec.ConfigValue<T> value, T newValue) {
        // A change still waiting to be written would overwrite this newer one.
        PENDING.remove(value);
        write(value, newValue);
    }

    /**
     * Writes one waiting value, or once the writes have settled, queues again any change a reload
     * undid; called every client tick.
     */
    public static void writePending() {
        Iterator<Map.Entry<ForgeConfigSpec.ConfigValue<?>, Object>> it = PENDING.entrySet().iterator();
        if (it.hasNext()) {
            Map.Entry<ForgeConfigSpec.ConfigValue<?>, Object> entry = it.next();
            it.remove();
            write(entry.getKey(), entry.getValue());
            if (repairing && PENDING.isEmpty()) {
                repairing = false;
                repairs++;
            }
        } else if (!EXPECTED.isEmpty() && --ticksToSettle <= 0) {
            queueUndone();
            if (PENDING.isEmpty()) {
                EXPECTED.clear();
            } else {
                repairing = true;
            }
        }
    }

    /** Goes up each time undone changes have been written again, so screens can show them. */
    public static int repairs() {
        return repairs;
    }

    private static void queueUndone() {
        EXPECTED.forEach((value, expected) -> {
            if (!value.get().equals(expected)) {
                PENDING.putIfAbsent(value, expected);
            }
        });
    }

    /** Writes every waiting value at once, when the game closes. */
    public static void writeAllPending() {
        if (PENDING.isEmpty() && EXPECTED.isEmpty()) {
            return;
        }
        stopReloading();
        queueUndone();
        while (!PENDING.isEmpty()) {
            writePending();
        }
    }

    /**
     * Stops Forge reloading the file when it changes, so writes made back to back can't be undone;
     * only for when the game is closing. Waits for a reload that's already running.
     */
    private static void stopReloading() {
        String file = ConfigTracker.INSTANCE.getConfigFileName(RpgHealthBar.MODID, ModConfig.Type.CLIENT);
        if (file != null) {
            FileWatcher.defaultInstance().removeWatch(Path.of(file));
            LockSupport.parkNanos(RELOAD_WAIT_NANOS);
        }
    }

    /** Updates a value saved with the positions (like a bar's size); written over the next few ticks. */
    public static <T> void queue(ForgeConfigSpec.ConfigValue<T> value, T newValue) {
        // Re-inserted, so a value queued again is written after the others queued with it.
        PENDING.remove(value);
        PENDING.put(value, newValue);
    }

    /**
     * A value as last changed, including a change not written yet, or one a reload has undone for
     * now. For positions, and for deciding whether a setting needs changing.
     */
    @SuppressWarnings("unchecked")
    public static <T> T read(ForgeConfigSpec.ConfigValue<T> value) {
        Object changed = PENDING.containsKey(value) ? PENDING.get(value) : EXPECTED.get(value);
        return changed != null ? (T) changed : value.get();
    }

    @SuppressWarnings("unchecked")
    private static <T> void write(ForgeConfigSpec.ConfigValue<T> value, Object newValue) {
        value.set((T) newValue);
        EXPECTED.put(value, newValue);
        ticksToSettle = SETTLE_TICKS;
    }
}
