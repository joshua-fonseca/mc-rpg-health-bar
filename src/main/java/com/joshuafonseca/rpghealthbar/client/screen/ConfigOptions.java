package com.joshuafonseca.rpghealthbar.client.screen;

import com.google.common.collect.ImmutableList;
import com.joshuafonseca.rpghealthbar.client.BarWidths;
import com.joshuafonseca.rpghealthbar.compat.AppleSkinCompat;
import com.joshuafonseca.rpghealthbar.compat.CompatNotes;
import com.joshuafonseca.rpghealthbar.compat.ManaSource;
import com.joshuafonseca.rpghealthbar.compat.ThirstCompat;
import com.joshuafonseca.rpghealthbar.config.AbsorptionDisplay;
import com.joshuafonseca.rpghealthbar.config.AirPosition;
import com.joshuafonseca.rpghealthbar.config.BarSize;
import com.joshuafonseca.rpghealthbar.config.BarText;
import com.joshuafonseca.rpghealthbar.config.ClientConfig;
import com.joshuafonseca.rpghealthbar.config.ConfigType;
import com.joshuafonseca.rpghealthbar.config.EditMode;
import com.joshuafonseca.rpghealthbar.config.HalfBarMode;
import com.joshuafonseca.rpghealthbar.config.HealthUnit;
import com.joshuafonseca.rpghealthbar.config.LevelText;
import com.joshuafonseca.rpghealthbar.config.ThirstMode;
import com.joshuafonseca.rpghealthbar.config.XpBarMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraftforge.common.ForgeConfigSpec;
import org.lwjgl.glfw.GLFW;

/**
 * The options both config types list: the Legacy screen ({@link RpgConfigScreen}) and the window over
 * the HUD Editor ({@link ConfigEditorScreen}). Also keeps the settings as they were when the screen
 * opened, to put them back when the changes aren't saved.
 */
final class ConfigOptions {
    static final int ROW_HEIGHT = 24;
    static final int BUTTON_HEIGHT = 20;
    static final int BUTTON_GAP = 10;
    static final int LABEL_COLOR = 0xFFFFFF;
    /** Options are "Name: ... [value]": the name as text on the left, a button with the value on the right. */
    private static final int VALUE_WIDTH = 110;
    /** Shorter in the window, which doesn't have the longest one, "Edit in HUD Editor". */
    private static final int WINDOW_VALUE_WIDTH = 80;
    private static final int RESET_WIDTH = 120;
    private static final int HEADER_COLOR = 0xFFFFFF;
    /** Dark yellow, for a note that a supported mod is installed. */
    private static final int NOTE_COLOR = 0xC8A43C;
    /** Darker, for the note on whether Iron's Spells is installed. */
    private static final int IRONS_NOTE_COLOR = 0x8C8C8C;
    private static final int DIVIDER_COLOR = 0x80FFFFFF;
    private static final int NOTE_GAP = 6;
    /** The compatibility notes: green when all is well, red for a problem. */
    private static final int COMPAT_OK_COLOR = 0x55FF55;
    private static final int COMPAT_PROBLEM_COLOR = 0xFF5555;
    /** Notes that are just good to know, and their count when none is a problem. */
    private static final int COMPAT_INFO_COLOR = 0xFFFFFF;
    /** Between the notes' + button and its label. */
    private static final int COMPAT_GAP = 6;
    /** How far the notes are indented: under the label, past the + button. */
    private static final int NOTE_INDENT = BUTTON_HEIGHT + COMPAT_GAP;
    /** Space between one compatibility note and the next. */
    private static final int BETWEEN_NOTES = 6;

    /** The settings these options change. Item Name and the HUD's positions are saved by their own screens. */
    private static final List<ForgeConfigSpec.ConfigValue<?>> EDITED = edited();

    private final Screen screen;
    /** In the window over the HUD Editor, which has no use for the buttons that open it. */
    private final boolean inEditor;
    /** Opens the other config type's screen. */
    private final Runnable switchType;
    private final Runnable reset;
    private final Map<ForgeConfigSpec.ConfigValue<?>, Object> opened = new HashMap<>();
    /** Whether the compatibility notes are shown; they start hidden. */
    private boolean compatOpen;
    /** A change added or removed some rows since they were last added. */
    private boolean rowsChanged;
    /** {@link ClientConfig#repairs} as of the rows last being added. */
    private int shownRepairs;
    /** The rows' width as of then, which the notes are wrapped to. */
    private int shownWidth;

    ConfigOptions(Screen screen, boolean inEditor, Runnable switchType, Runnable reset) {
        this.screen = screen;
        this.inEditor = inEditor;
        this.switchType = switchType;
        this.reset = reset;
        for (ForgeConfigSpec.ConfigValue<?> value : EDITED) {
            this.opened.put(value, ClientConfig.read(value));
        }
    }

    /** Whether a setting isn't as it was when the screen opened. */
    boolean changed() {
        return this.opened.entrySet().stream().anyMatch(entry -> !ClientConfig.read(entry.getKey()).equals(entry.getValue()));
    }

    /** Puts the settings back as they were when the screen opened. */
    void restore() {
        this.opened.forEach((value, opened) -> restore(value, opened));
    }

    @SuppressWarnings("unchecked")
    private static <T> void restore(ForgeConfigSpec.ConfigValue<T> value, Object opened) {
        if (!ClientConfig.read(value).equals(opened)) {
            ClientConfig.set(value, (T) opened);
        }
    }

    /**
     * Unsaved changes: Yes runs {@code save}, No {@code discard}, and Esc goes back to {@code screen}.
     */
    static void askToSave(Screen screen, Runnable save, Runnable discard) {
        Minecraft.getInstance().setScreen(new ConfirmScreen(yes -> (yes ? save : discard).run(),
                Component.translatable("rpghealthbar.config.unsaved.title"), Component.translatable("rpghealthbar.config.unsaved.message")) {
            @Override
            public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
                if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                    this.minecraft.setScreen(screen);
                    return true;
                }
                return super.keyPressed(keyCode, scanCode, modifiers);
            }
        });
    }

    /**
     * Reset to Defaults: asks first. Yes puts every setting back to its default and saves it, HUD
     * position and item name height included, then runs {@code afterReset}; No, or Esc, leaves them.
     */
    void confirmReset(Runnable afterReset) {
        Minecraft.getInstance().setScreen(new ConfirmScreen(reset -> {
            if (reset) {
                ClientConfig.resetToDefaults();
                for (ForgeConfigSpec.ConfigValue<?> value : EDITED) {
                    // Not read back: a reload may briefly undo a reset value before it's written again.
                    this.opened.put(value, value.getDefault());
                }
                afterReset.run();
            }
            Minecraft.getInstance().setScreen(this.screen);
        }, Component.translatable("rpghealthbar.config.reset.title"), Component.translatable("rpghealthbar.config.reset.message")));
    }

    Button itemNameButton() {
        return Button.builder(Component.translatable("rpghealthbar.config.itemName"),
                        button -> Minecraft.getInstance().setScreen(new ItemNameScreen(this.screen)))
                .size(0, BUTTON_HEIGHT)
                .build();
    }

    Button hudEditorButton() {
        return Button.builder(Component.translatable("rpghealthbar.config.moveHud"),
                        button -> Minecraft.getInstance().setScreen(new HudEditScreen(this.screen)))
                .size(0, BUTTON_HEIGHT)
                .build();
    }

    /**
     * The notes, each wrapped to the list's width, laid out one after another with the same gap
     * between them, then split over as many rows as they need. Laying them out together keeps the
     * gaps even at any width, instead of each note rounding up to whole rows.
     */
    private void addNotes(OptionList list, List<Component> notes, List<Integer> colors) {
        List<NoteLine> lines = new ArrayList<>();
        // The first line sits where a one-line note centered in a row would.
        int y = (BUTTON_HEIGHT - Minecraft.getInstance().font.lineHeight) / 2 + 1;
        for (int i = 0; i < notes.size(); i++) {
            if (i > 0) {
                y += BETWEEN_NOTES;
            }
            // Mod names are colored, except in a problem note, which stays all red.
            Component text = colors.get(i) == COMPAT_PROBLEM_COLOR ? notes.get(i) : ManaSource.colorNames(notes.get(i));
            for (FormattedCharSequence line : Minecraft.getInstance().font.split(text, list.getRowWidth() - NOTE_INDENT)) {
                lines.add(new NoteLine(line, y, colors.get(i)));
                y += Minecraft.getInstance().font.lineHeight;
            }
        }
        int rows = Math.max(1, Mth.positiveCeilDiv(y + NoteRow.BOTTOM, ROW_HEIGHT));
        for (int row = 0; row < rows; row++) {
            list.addEntry(new NoteRow(lines, row));
        }
    }

    /**
     * Whether the rows have to be added again to show the settings as they are. Asked each frame
     * rather than done on the click that changed one, as that still focuses its row afterwards.
     */
    boolean outdated(OptionList list) {
        // An option may also be showing a value from before it was written again.
        return this.rowsChanged || this.shownRepairs != ClientConfig.repairs() || this.compatOpen && this.shownWidth != list.getRowWidth();
    }

    void addTo(OptionList list, boolean positioning) {
        this.rowsChanged = false;
        this.shownRepairs = ClientConfig.repairs();
        this.shownWidth = list.getRowWidth();
        // Compatibility notes: a + button and its label open them; a supported mod that's too
        // old, or that couldn't be read, is listed, otherwise a line says all is well.
        List<CompatNotes.Note> notes = CompatNotes.notes();
        list.addEntry(new CompatRow(notes.size(), this.compatOpen, () -> {
            this.compatOpen = !this.compatOpen;
            this.rowsChanged = true;
        }));
        if (this.compatOpen) {
            List<Component> texts = new ArrayList<>();
            List<Integer> colors = new ArrayList<>();
            if (!CompatNotes.anyProblem(notes)) {
                texts.add(Component.translatable("rpghealthbar.config.compat.none"));
                colors.add(COMPAT_OK_COLOR);
            }
            for (CompatNotes.Note note : notes) {
                texts.add(note.text());
                colors.add(note.problem() ? COMPAT_PROBLEM_COLOR : COMPAT_INFO_COLOR);
            }
            addNotes(list, texts, colors);
        }

        list.addEntry(option("enabled", new Boolean[]{true, false}, ClientConfig.read(ClientConfig.ENABLED),
                on -> Component.translatable("rpghealthbar.config.enabled." + (on ? "on" : "off")), on -> {
                    ClientConfig.set(ClientConfig.ENABLED, on);
                    this.rowsChanged = true;
                }, "on", "off"));
        // Saved only once the other screen opens, which may ask about unsaved changes first.
        list.addEntry(option("configType", ConfigType.values(), this.inEditor ? ConfigType.NEW : ConfigType.LEGACY, ConfigType::displayName,
                type -> this.switchType.run(), "new", "legacy"));
        // The width rows change with it.
        list.addEntry(option("editMode", EditMode.values(), ClientConfig.read(ClientConfig.EDIT_MODE), EditMode::displayName, mode -> {
            ClientConfig.set(ClientConfig.EDIT_MODE, mode);
            this.rowsChanged = true;
        }, "simple", "advanced"));

        list.addEntry(new Header(Component.translatable("rpghealthbar.config.section.armorHunger"),
                survivalDetected(), NOTE_COLOR));
        // Each click cycles Vanilla → Bar → Hidden.
        // A bar's size row comes and goes with the mode, so changing it refills the rows.
        list.addEntry(option("armorMode", new HalfBarMode[] {HalfBarMode.VANILLA, HalfBarMode.BAR, HalfBarMode.HIDDEN}, ClientConfig.read(ClientConfig.ARMOR_MODE), HalfBarMode::displayName, mode -> {
            ClientConfig.set(ClientConfig.ARMOR_MODE, mode);
            this.rowsChanged = true;
        }, "vanilla", "bar", "hidden"));
        addSizeRow(list, "armor", ClientConfig.read(ClientConfig.ARMOR_MODE) == HalfBarMode.BAR, false);
        list.addEntry(option("hungerMode", HalfBarMode.values(), ClientConfig.read(ClientConfig.HUNGER_MODE), HalfBarMode::displayName, mode -> {
            ClientConfig.set(ClientConfig.HUNGER_MODE, mode);
            this.rowsChanged = true;
        }, "vanilla", "bar", "vertical", "hidden"));
        addSizeRow(list, "hunger", ClientConfig.read(ClientConfig.HUNGER_MODE) == HalfBarMode.BAR, ClientConfig.read(ClientConfig.HUNGER_MODE) == HalfBarMode.VERTICAL);
        if (ThirstCompat.isAvailable()) {
            list.addEntry(option("thirstMode", ThirstMode.values(), ClientConfig.read(ClientConfig.THIRST_MODE), ThirstMode::displayName, mode -> {
                ClientConfig.set(ClientConfig.THIRST_MODE, mode);
                this.rowsChanged = true;
            }, "vanilla", "bar", "vertical", "hidden"));
            addSizeRow(list, "thirst", ClientConfig.read(ClientConfig.THIRST_MODE) == ThirstMode.BAR, ClientConfig.read(ClientConfig.THIRST_MODE) == ThirstMode.VERTICAL);
        }
        list.addEntry(option("airPosition", AirPosition.values(), ClientConfig.AIR_POSITION, AirPosition::displayName, "above", "below"));

        list.addEntry(new Header(Component.translatable("rpghealthbar.config.section.health"), null, NOTE_COLOR));
        list.addEntry(option("healthUnit", HealthUnit.values(), ClientConfig.HEALTH_UNIT, HealthUnit::displayName, "hp", "hearts"));
        list.addEntry(option("absorptionDisplay", AbsorptionDisplay.values(), ClientConfig.ABSORPTION_DISPLAY, AbsorptionDisplay::displayName, "separate", "combined", "separate_right"));
        list.addEntry(textOption("healthText", ClientConfig.healthText(), ClientConfig.HEALTH_TEXT, ClientConfig.SHOW_HEALTH_TEXT));
        addWidthOption(list, "healthSize", ClientConfig.HEALTH_SIZE);

        // The header names the mana mods found; each one's options are listed only with that mod.
        List<ManaSource> manaMods = Arrays.stream(ManaSource.values()).filter(ManaSource::available).toList();
        list.addEntry(new Header(Component.translatable("rpghealthbar.config.section.mana"), manaDetected(manaMods), IRONS_NOTE_COLOR));
        for (ManaSource source : manaMods) {
            list.addEntry(textOption(source.textKey(), source.text(), source.textValue(), source.legacyTextShown()));
            addWidthOption(list, source.sizeKey(), source.size());
            if (source.bubblesValue() != null) {
                list.addEntry(option("arsManaBubbles", new Boolean[]{true, false}, source.bubblesValue(),
                        on -> Component.translatable("rpghealthbar.config.arsManaBubbles." + (on ? "on" : "off")), "on", "off"));
            }
        }

        list.addEntry(new Header(Component.translatable("rpghealthbar.config.section.xp"), null, NOTE_COLOR));
        list.addEntry(option("xpBar", XpBarMode.values(), ClientConfig.xpBar(), XpBarMode::displayName, mode -> {
            ClientConfig.set(ClientConfig.XP_BAR, mode);
            // The choice replaces a Hidden saved before this option existed.
            if (!ClientConfig.read(ClientConfig.XP_BAR_SHOWN)) {
                ClientConfig.set(ClientConfig.XP_BAR_SHOWN, true);
            }
            this.rowsChanged = true;
        }, "shown", "level_only", "hidden"));
        // Without a level there's no place for it to set, so it's greyed out.
        list.addEntry(option("levelText", LevelText.values(), ClientConfig.LEVEL_TEXT, LevelText::displayName, "center", "left", "right")
                .active(ClientConfig.xpBar() != XpBarMode.HIDDEN));
        // Listed whatever XP Bar is on, as the jump bar has this width too.
        addWidthOption(list, "xpWidth", ClientConfig.XP_SIZE);

        if (positioning) {
            list.addEntry(new Header(Component.translatable("rpghealthbar.config.section.positioning"), null, NOTE_COLOR));
            list.addEntry(new WidgetRow(null, itemNameButton(), hudEditorButton()).described(description("itemName"), hudEditorTooltip()));
        }
        if (this.inEditor) {
            list.addEntry(new WidgetRow(null, Button.builder(Component.translatable("rpghealthbar.config.reset"), button -> this.reset.run())
                    .size(RESET_WIDTH, BUTTON_HEIGHT)
                    .build()));
        }
    }

    /**
     * A bar's width: Full or Half in Simple edit mode; in Advanced, a button that opens the HUD
     * Editor, where the bar's ends are dragged, or nothing if that's already open.
     */
    private void addWidthOption(OptionList list, String key, ForgeConfigSpec.EnumValue<BarSize> preset) {
        if (!BarWidths.advanced()) {
            list.addEntry(option(key, BarSize.values(), preset, BarSize::displayName, "full", "half"));
        } else if (!this.inEditor) {
            list.addEntry(widthRow(key));
        }
    }

    /**
     * Advanced mode only: the armor, hunger or thirst bar's width, or an upright one's height. There's
     * none for icons, which can't be resized, and Simple mode has no presets for these. In the HUD
     * Editor the bar is right there.
     */
    private void addSizeRow(OptionList list, String stat, boolean bar, boolean upright) {
        if (this.inEditor) {
            return;
        }
        if (BarWidths.advanced() && bar) {
            list.addEntry(widthRow(stat + "Size"));
        } else if (BarWidths.advanced() && upright) {
            list.addEntry(editorRow(stat + "Height", "rpghealthbar.config.editInHudEditor.tooltip.height"));
        }
    }

    /** A bar's width, changed in the HUD Editor. */
    private WidgetRow widthRow(String key) {
        return editorRow(key, "rpghealthbar.config.editInHudEditor.tooltip");
    }

    private WidgetRow editorRow(String key, String howKey) {
        return new WidgetRow(label(key),
                Button.builder(Component.translatable("rpghealthbar.config.editInHudEditor"), button -> Minecraft.getInstance().setScreen(editorFor(key)))
                        .size(VALUE_WIDTH, BUTTON_HEIGHT)
                        .build())
                .described(advancedTooltip(key, howKey));
    }

    /**
     * The HUD Editor for a size's button, in a view that shows the bar: Mount View for the XP bar's
     * width with XP Bar on Hidden, to show the jump bar, and never Mount View for hunger and thirst.
     */
    private HudEditScreen editorFor(String key) {
        if (key.equals("xpWidth") && ClientConfig.xpBar() == XpBarMode.HIDDEN) {
            return HudEditScreen.inView(this.screen, true);
        }
        return key.startsWith("hunger") || key.startsWith("thirst") ? HudEditScreen.inView(this.screen, false) : new HudEditScreen(this.screen);
    }

    /**
     * A size's tooltip in Advanced mode: "Advanced Mode:" in cyan, what the size is, and how to
     * change it in the HUD Editor.
     */
    private static Component advancedTooltip(String key, String howKey) {
        return Component.translatable("rpghealthbar.config.advancedModeTitle").withStyle(ChatFormatting.AQUA)
                .append(" ").append(Component.translatable("rpghealthbar.config." + key + ".tooltip").withStyle(ChatFormatting.WHITE))
                .append(" ").append(Component.translatable(howKey).withStyle(ChatFormatting.WHITE));
    }

    /** The HUD Editor button's tooltip; in Advanced mode, with how to resize the bars ("advanced mode" in cyan). */
    static Component hudEditorTooltip() {
        MutableComponent text = Component.translatable("rpghealthbar.config.moveHud.tooltip");
        if (BarWidths.advanced()) {
            Component mode = Component.translatable("rpghealthbar.config.advancedMode").withStyle(ChatFormatting.AQUA);
            text.append("\n\n").append(Component.translatable("rpghealthbar.config.moveHud.tooltip.advanced", mode));
        }
        return text;
    }

    /** An option's name with a colon, as written left of its button. */
    private static Component label(String key) {
        return Component.translatable("rpghealthbar.config." + key).append(":");
    }

    /** A "Name: [value]" row, whose button cycles through the values and saves each change. */
    private <T> WidgetRow option(String key, T[] values, ForgeConfigSpec.ConfigValue<T> value, Function<T, Component> displayName,
                                 String... tooltipValues) {
        return option(key, values, ClientConfig.read(value), displayName, newValue -> ClientConfig.set(value, newValue), tooltipValues);
    }

    /**
     * A "Name: [value]" row; {@code tooltipValues} name each value's paragraph in the hover text,
     * the default first.
     */
    private <T> WidgetRow option(String key, T[] values, T current, Function<T, Component> displayName, Consumer<T> onChange,
                                 String... tooltipValues) {
        Component name = Component.translatable("rpghealthbar.config." + key);
        return new WidgetRow(label(key), CycleButton.builder(displayName)
                .withValues(values)
                .withInitialValue(current)
                .displayOnlyValue()
                .create(0, 0, this.inEditor ? WINDOW_VALUE_WIDTH : VALUE_WIDTH, BUTTON_HEIGHT, name, (button, newValue) -> onChange.accept(newValue)))
                .described(description(key, tooltipValues));
    }

    private static List<ForgeConfigSpec.ConfigValue<?>> edited() {
        List<ForgeConfigSpec.ConfigValue<?>> edited = new ArrayList<>(List.of(ClientConfig.ENABLED, ClientConfig.ARMOR_MODE,
                ClientConfig.HUNGER_MODE, ClientConfig.THIRST_MODE, ClientConfig.AIR_POSITION, ClientConfig.HEALTH_UNIT, ClientConfig.ABSORPTION_DISPLAY,
                ClientConfig.HEALTH_TEXT, ClientConfig.SHOW_HEALTH_TEXT, ClientConfig.HEALTH_SIZE));
        for (ManaSource source : ManaSource.values()) {
            edited.add(source.textValue());
            if (source.legacyTextShown() != null) {
                edited.add(source.legacyTextShown());
            }
            edited.add(source.size());
            if (source.bubblesValue() != null) {
                edited.add(source.bubblesValue());
            }
        }
        edited.addAll(List.of(ClientConfig.LEVEL_TEXT, ClientConfig.EDIT_MODE, ClientConfig.XP_BAR,
                ClientConfig.XP_BAR_SHOWN, ClientConfig.XP_SIZE));
        return edited;
    }

    /** Which of AppleSkin and Thirst Was Taken 2 were found, for the Armor + Hunger header; null for neither. */
    @Nullable
    private static Component survivalDetected() {
        boolean appleSkin = AppleSkinCompat.isInstalled();
        if (ThirstCompat.isAvailable()) {
            return Component.translatable(appleSkin ? "rpghealthbar.config.appleSkinThirstDetected" : "rpghealthbar.config.thirstDetected");
        }
        return appleSkin ? Component.translatable("rpghealthbar.config.appleSkinDetected") : null;
    }

    /** "(Iron's + Confluence detected)", or that none was. */
    private static Component manaDetected(List<ManaSource> found) {
        if (found.isEmpty()) {
            return Component.translatable("rpghealthbar.config.manaNotDetected");
        }
        MutableComponent names = found.get(0).displayName().copy();
        for (ManaSource source : found.subList(1, found.size())) {
            names.append(" + ").append(source.displayName());
        }
        return Component.translatable("rpghealthbar.config.manaDetected", names);
    }

    /**
     * Where a bar's numbers go. Setting it also clears the Off saved before this option existed
     * ({@code legacyShown}), so the choice takes effect.
     *
     * @param legacyShown the setting from before {@code value}, or null
     */
    private WidgetRow textOption(String key, BarText current, ForgeConfigSpec.EnumValue<BarText> value, @Nullable ForgeConfigSpec.BooleanValue legacyShown) {
        return option(key, BarText.values(), current, BarText::displayName, text -> {
            ClientConfig.set(value, text);
            if (legacyShown != null && !ClientConfig.read(legacyShown)) {
                ClientConfig.set(legacyShown, true);
            }
        }, "left", "right", "center", "off");
    }

    /**
     * Hover text: a description, then each possible value on its own paragraph with its name highlighted.
     * The first value is the default. Also used by the Item Name and HUD Editor pages.
     */
    static Tooltip tooltip(String option, String... values) {
        return Tooltip.create(description(option, values));
    }

    static Component description(String option, String... values) {
        String key = "rpghealthbar.config." + option + ".tooltip";
        MutableComponent text = Component.translatable(key);
        for (int i = 0; i < values.length; i++) {
            String valueKey = key + "." + values[i];
            text.append("\n\n").append(Component.translatable(valueKey + ".name").withStyle(ChatFormatting.GOLD));
            if (i == 0) {
                text.append(" ").append(Component.translatable("rpghealthbar.config.tooltip.default").withStyle(ChatFormatting.GRAY));
            }
            text.append(Component.literal(": ").withStyle(ChatFormatting.GOLD)).append(Component.translatable(valueKey));
        }
        return ManaSource.colorNames(text);
    }

    /** The color at that share of its opacity. Text colors may leave their opacity out, for solid. */
    static int faded(int color, float opacity) {
        if (opacity >= 1.0F) {
            return color;
        }
        int alpha = color >>> 24 == 0 ? 0xFF : color >>> 24;
        return Math.round(alpha * opacity) << 24 | color & 0xFFFFFF;
    }

    /** A list of the options; each screen draws its background and places it. */
    static class OptionList extends ContainerObjectSelectionList<Row> {
        OptionList(Minecraft minecraft, int width, int height, int top, int bottom) {
            super(minecraft, width, height, top, bottom, ROW_HEIGHT);
            this.centerListVertically = false;
        }

        @Override
        public int addEntry(Row row) {
            return super.addEntry(row);
        }

        /** An option's place in the list: its row, not counting the notes', and which of the row's buttons it is. */
        record Spot(int row, int widget) {
        }

        /** Without the notes, which take up more or fewer rows as the width changes. */
        private List<Row> optionRows() {
            return children().stream().filter(row -> !(row instanceof NoteRow)).toList();
        }

        /** The focused option's place, or null without one. */
        @Nullable
        Spot focusedSpot() {
            Row focused = getFocused();
            if (focused == null || focused.getFocused() == null) {
                return null;
            }
            int row = optionRows().indexOf(focused);
            int widget = focused.children().indexOf(focused.getFocused());
            return row < 0 || widget < 0 ? null : new Spot(row, widget);
        }

        /** Focuses the option there, if there still is one. */
        void focus(@Nullable Spot spot) {
            List<Row> rows = optionRows();
            if (spot != null && spot.row() < rows.size() && spot.widget() < rows.get(spot.row()).children().size()) {
                Row row = rows.get(spot.row());
                row.setFocused(row.children().get(spot.widget()));
                setFocused(row);
            }
        }

        /** Adds every row again with fresh values, and keeps the focus on the same option and the scroll position. */
        void refill(Runnable addRows) {
            double scroll = getScrollAmount();
            Spot focused = focusedSpot();
            setFocused(null);
            clearEntries();
            addRows.run();
            focus(focused);
            setScrollAmount(scroll);
        }

        /**
         * The description of the widget under the mouse, or else of the one reached with the
         * keyboard; null for neither.
         */
        @Nullable
        Component description(int mouseX, int mouseY) {
            if (isMouseOver(mouseX, mouseY) && getEntryAtPosition(mouseX, mouseY) instanceof WidgetRow row) {
                for (AbstractWidget widget : row.widgets) {
                    if (row.widgets.size() == 1 || widget.isMouseOver(mouseX, mouseY)) {
                        return row.description(widget);
                    }
                }
            }
            if (this.minecraft.getLastInputType().isKeyboard() && this.minecraft.screen != null
                    && this.minecraft.screen.getFocused() == this && getFocused() instanceof WidgetRow row
                    && row.getFocused() instanceof AbstractWidget widget) {
                return row.description(widget);
            }
            return null;
        }

        /** How solid the options are drawn, from 0 to 1. */
        void setOpacity(float opacity) {
            children().forEach(row -> row.setOpacity(opacity));
        }

        /** Gives every widget its description as a tooltip, or takes the tooltips away. */
        void showTooltips(boolean shown) {
            for (Row row : children()) {
                if (row instanceof WidgetRow widgetRow) {
                    widgetRow.showTooltips(shown);
                }
            }
        }
    }

    /**
     * The rows give their widgets as Guava lists, like vanilla's: the list looks up a row's focused
     * widget in them when an arrow key is pressed, and it may have none, which List.of throws for.
     */
    abstract static class Row extends ContainerObjectSelectionList.Entry<Row> {
        private float opacity = 1.0F;

        void setOpacity(float opacity) {
            this.opacity = opacity;
            for (GuiEventListener child : children()) {
                if (child instanceof AbstractWidget widget) {
                    widget.setAlpha(opacity);
                }
            }
        }

        /** What to draw the row's own text and lines in; the widgets see to theirs. */
        int faded(int color) {
            return ConfigOptions.faded(color, this.opacity);
        }
    }

    /** A section's name and an optional note beside it, centered, with a divider under them. */
    private static class Header extends Row {
        private final Component name;
        @Nullable
        private final Component note;
        private final int noteColor;

        Header(Component name, @Nullable Component note, int noteColor) {
            this.name = name;
            this.note = note == null ? null : note.copy().withStyle(ChatFormatting.ITALIC);
            this.noteColor = noteColor;
        }

        @Override
        public void render(GuiGraphics graphics, int index, int top, int left, int width, int height, int mouseX, int mouseY,
                           boolean hovering, float partialTick) {
            int textTop = top + 6;
            Font font = Minecraft.getInstance().font;
            int textWidth = font.width(this.name) + (this.note != null ? NOTE_GAP + font.width(this.note) : 0);
            int x = left + (width - textWidth) / 2;
            graphics.drawString(font, this.name, x, textTop, faded(HEADER_COLOR));
            if (this.note != null) {
                graphics.drawString(font, this.note, x + font.width(this.name) + NOTE_GAP, textTop, faded(this.noteColor));
            }
            graphics.fill(left, textTop + 11, left + width, textTop + 12, faded(DIVIDER_COLOR));
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return ImmutableList.of();
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return ImmutableList.of();
        }
    }

    /**
     * The compatibility notes' row: a + button (− while they're open) and the label beside it, both
     * of which open and close them. How many notes there are follows the label, in white.
     */
    private static class CompatRow extends Row {
        private final Button button;
        private final Component label;
        private final Runnable toggle;
        private int labelLeft;
        private int labelTop;

        CompatRow(int count, boolean open, Runnable toggle) {
            this.toggle = toggle;
            this.button = Button.builder(Component.literal(open ? "-" : "+"), b -> toggle.run()).size(BUTTON_HEIGHT, BUTTON_HEIGHT).build();
            MutableComponent label = Component.translatable("rpghealthbar.config.compat").copy();
            if (count > 0) {
                label.append(" (" + count + ")");
            }
            this.label = label;
        }

        @Override
        public void render(GuiGraphics graphics, int index, int top, int left, int width, int height, int mouseX, int mouseY,
                           boolean hovering, float partialTick) {
            this.button.setPosition(left, top);
            this.button.render(graphics, mouseX, mouseY, partialTick);
            this.labelLeft = left + NOTE_INDENT;
            this.labelTop = top;
            graphics.drawString(Minecraft.getInstance().font, this.label, this.labelLeft, top + (BUTTON_HEIGHT - 8) / 2, faded(LABEL_COLOR));
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int mouseButton) {
            if (super.mouseClicked(mouseX, mouseY, mouseButton)) {
                return true;
            }
            int labelWidth = Minecraft.getInstance().font.width(this.label);
            if (mouseButton == 0 && mouseX >= this.labelLeft && mouseX < this.labelLeft + labelWidth
                    && mouseY >= this.labelTop && mouseY < this.labelTop + BUTTON_HEIGHT) {
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                this.toggle.run();
                // As if the button was clicked, so the keyboard goes on from it.
                setFocused(this.button);
                return true;
            }
            return false;
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return ImmutableList.of(this.button);
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return ImmutableList.of(this.button);
        }
    }

    /** One wrapped line of a note, {@code y} from the top of the notes' first row. */
    private record NoteLine(FormattedCharSequence text, int y, int color) {
    }

    /** One row of the notes, drawing the lines that start in it. */
    private static class NoteRow extends Row {
        /** Space kept under the last note before the next row. */
        static final int BOTTOM = 2;
        private final List<NoteLine> lines;
        private final int row;

        NoteRow(List<NoteLine> lines, int row) {
            this.lines = lines;
            this.row = row;
        }

        @Override
        public void render(GuiGraphics graphics, int index, int top, int left, int width, int height, int mouseX, int mouseY,
                           boolean hovering, float partialTick) {
            Font font = Minecraft.getInstance().font;
            int rowTop = this.row * ROW_HEIGHT;
            for (NoteLine line : this.lines) {
                if (line.y() >= rowTop && line.y() < rowTop + ROW_HEIGHT) {
                    graphics.drawString(font, line.text(), left + NOTE_INDENT, top - rowTop + line.y(), faded(line.color()));
                }
            }
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return ImmutableList.of();
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return ImmutableList.of();
        }
    }

    /**
     * With a name: the name on the left and one button on the right. Without: one button is centered
     * at its own width, and more share the row's width.
     */
    private static class WidgetRow extends Row {
        @Nullable
        private final Component label;
        private final List<AbstractWidget> widgets;
        /** What each widget does, in their order, and the same as tooltips. */
        private List<Component> descriptions = List.of();
        private List<Tooltip> tooltips = List.of();


        WidgetRow(@Nullable Component label, AbstractWidget... widgets) {
            this.label = label;
            this.widgets = ImmutableList.copyOf(widgets);
        }

        WidgetRow described(Component... descriptions) {
            this.descriptions = List.of(descriptions);
            this.tooltips = this.descriptions.stream().map(Tooltip::create).toList();
            return this;
        }

        /** Greys the row's widgets out, so they can't be used, unless {@code active}. */
        WidgetRow active(boolean active) {
            this.widgets.forEach(widget -> widget.active = active);
            return this;
        }

        void showTooltips(boolean shown) {
            for (int i = 0; i < this.tooltips.size(); i++) {
                this.widgets.get(i).setTooltip(shown ? this.tooltips.get(i) : null);
            }
        }

        @Nullable
        Component description(AbstractWidget widget) {
            int index = this.widgets.indexOf(widget);
            return index >= 0 && index < this.descriptions.size() ? this.descriptions.get(index) : null;
        }

        @Override
        public void render(GuiGraphics graphics, int index, int top, int left, int width, int height, int mouseX, int mouseY,
                           boolean hovering, float partialTick) {
            if (this.label != null) {
                graphics.drawString(Minecraft.getInstance().font, this.label, left, top + (BUTTON_HEIGHT - 8) / 2, faded(LABEL_COLOR));
                AbstractWidget button = this.widgets.get(0);
                button.setPosition(left + width - button.getWidth(), top);
            } else if (this.widgets.size() == 1) {
                AbstractWidget button = this.widgets.get(0);
                button.setPosition(left + (width - button.getWidth()) / 2, top);
            } else {
                int each = (width - BUTTON_GAP * (this.widgets.size() - 1)) / this.widgets.size();
                for (int i = 0; i < this.widgets.size(); i++) {
                    AbstractWidget widget = this.widgets.get(i);
                    widget.setWidth(each);
                    widget.setPosition(left + i * (each + BUTTON_GAP), top);
                }
            }
            for (AbstractWidget widget : this.widgets) {
                widget.render(graphics, mouseX, mouseY, partialTick);
            }
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return this.widgets;
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return this.widgets;
        }
    }
}
