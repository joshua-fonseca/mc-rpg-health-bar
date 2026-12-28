package com.joshuafonseca.rpghealthbar.client.screen;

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
import com.joshuafonseca.rpghealthbar.config.EditMode;
import com.joshuafonseca.rpghealthbar.config.HalfBarMode;
import com.joshuafonseca.rpghealthbar.config.ThirstMode;
import com.joshuafonseca.rpghealthbar.config.HealthUnit;
import com.joshuafonseca.rpghealthbar.config.LevelText;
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
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.lwjgl.glfw.GLFW;

/**
 * Opened from Mods → RPG Health Bar → Config. The options are in sections, in a list that scrolls
 * when the window is too small. Changes show on the HUD right away; Save Settings keeps them, and
 * Back to Mods (or Esc) asks whether to keep them.
 */
public class RpgConfigScreen extends Screen {
    private static final int ROW_WIDTH = 310;
    /** Narrower, to the right, when there's room for the preview on the left. */
    private static final int PREVIEW_ROW_WIDTH = 260;
    /** Either side of the rows, inside the list: room for the scrollbar. */
    private static final int LIST_SIDE = 18;
    private static final int PREVIEW_MARGIN = 8;
    /** Between the preview and the list (whose rows have {@link #LIST_SIDE} more inside it). */
    private static final int PREVIEW_GAP = 8;
    /** The preview is left out if the space beside the options is narrower than this share of the hotbar. */
    private static final float MIN_PREVIEW_SCALE = 0.7F;
    /** The most of the height beside the list the preview takes; the description is under it. */
    private static final float PREVIEW_HEIGHT_SHARE = 0.5F;
    /** The widest a description beside the list is wrapped, and the room above it. */
    private static final int DESCRIPTION_MAX_WIDTH = 220;
    private static final int DESCRIPTION_TOP = 8;
    private static final int DESCRIPTION_BOTTOM = 4;
    /** The least height the longest description fits in, shrunk as far as it goes; the buttons only go above it if this is left. */
    private static final int DESCRIPTION_MIN_HEIGHT = 64;
    /** The narrowest the two buttons under the preview get, if the column has that much; otherwise they're as wide as the preview. */
    private static final int SIDE_BUTTONS_MIN_WIDTH = 160;
    private static final ResourceLocation MENU_LIST_BACKGROUND = ResourceLocation.withDefaultNamespace("textures/gui/menu_list_background.png");
    private static final ResourceLocation INWORLD_MENU_LIST_BACKGROUND = ResourceLocation.withDefaultNamespace("textures/gui/inworld_menu_list_background.png");
    private static final int ROW_HEIGHT = 24;
    private static final int BUTTON_HEIGHT = 20;
    /** Options are "Name: ... [value]": the name as text on the left, a button with the value on the right. */
    private static final int VALUE_WIDTH = 110;
    private static final int BUTTON_GAP = 10;
    /** Three footer buttons fit a window 400 GUI pixels wide. */
    private static final int FOOTER_BUTTON_WIDTH = 120;
    private static final int LABEL_COLOR = 0xFFFFFF;
    private static final int HEADER_COLOR = 0xFFFFFF;
    /** Dark yellow, for a note that a supported mod is installed. */
    private static final int NOTE_COLOR = 0xC8A43C;
    /** Darker, for the note on whether Iron's Spells is installed. */
    private static final int IRONS_NOTE_COLOR = 0x8C8C8C;
    /** Room either side of the Mod State button's text. */
    private static final int TOGGLE_PADDING = 24;
    private static final int DIVIDER_COLOR = 0x80FFFFFF;
    private static final int NOTE_GAP = 6;
    /** Gap between the title and the preview button beside it. */
    private static final int TITLE_GAP = 8;
    /** The Edit Mode button: room either side of its text, and from the screen's right edge. */
    private static final int EDIT_MODE_PADDING = 8;
    private static final int EDIT_MODE_MARGIN = 8;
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

    /** The settings this screen changes, put back by Back. Item Name and HUD Editor save on their own pages. */
    private static final List<ModConfigSpec.ConfigValue<?>> EDITED = edited();

    private final Screen parent;
    private final Map<ModConfigSpec.ConfigValue<?>, Object> opened = new HashMap<>();
    private final HeaderAndFooterLayout layout = new HeaderAndFooterLayout(this);
    @Nullable
    private OptionList list;
    /**
     * The column left of the list, holding the preview and the descriptions: its width, or 0 with the
     * preview off or no room for it, when the descriptions are tooltips. Centered at previewX.
     */
    private int sideWidth;
    private int descriptionY;
    /** The height the preview takes, with the space around it, or 0 when it isn't drawn; and that height's middle. */
    private int previewHeight;
    private int previewX;
    private int previewY;
    /**
     * Item Name and HUD Editor, under the preview. Without the preview, or the height for them there,
     * they're hidden and the list has them as its last section instead.
     */
    @Nullable
    private Button itemNameButton;
    @Nullable
    private Button hudEditorButton;
    private boolean buttonsUnderPreview;
    @Nullable
    private PreviewButton previewButton;
    private final Tooltip editModeTooltip = tooltip("editMode", "simple", "advanced");
    /** Top right: Simple or Advanced, with "Edit mode:" to its left. */
    @Nullable
    private CycleButton<EditMode> editModeButton;
    /** Whether the compatibility notes are shown; they start hidden. */
    private boolean compatOpen;
    /** The row width the open notes were wrapped to. */
    private int notesRowWidth;

    public RpgConfigScreen(Screen parent) {
        super(Component.translatable("rpghealthbar.config.title"));
        this.parent = parent;
        for (ModConfigSpec.ConfigValue<?> value : EDITED) {
            this.opened.put(value, value.get());
        }
    }

    @Override
    protected void init() {
        // Built once: on resize only repositionElements runs. Coming back from Item Name, HUD Editor
        // or the unsaved changes prompt, added() refills the rows and keeps the scroll position.
        this.layout.addTitleHeader(this.title, this.font);
        this.list = this.layout.addToContents(new OptionList(this.minecraft, this.width, this.layout));
        addOptions(this.list);
        LinearLayout footer = this.layout.addToFooter(LinearLayout.horizontal().spacing(8));
        footer.addChild(Button.builder(Component.translatable("rpghealthbar.config.back"), button -> onClose()).width(FOOTER_BUTTON_WIDTH).build());
        footer.addChild(Button.builder(Component.translatable("rpghealthbar.config.save"), button -> save()).width(FOOTER_BUTTON_WIDTH).build());
        footer.addChild(Button.builder(Component.translatable("rpghealthbar.config.reset"), button -> confirmReset()).width(FOOTER_BUTTON_WIDTH).build());
        this.layout.visitWidgets(this::addRenderableWidget);
        this.previewButton = addRenderableWidget(new PreviewButton(button -> {
            ClientConfig.set(ClientConfig.SHOW_PREVIEW, !ClientConfig.SHOW_PREVIEW.get());
            repositionElements();
        }));
        int editModeWidth = EDIT_MODE_PADDING * 2 + Math.max(this.font.width(EditMode.SIMPLE.displayName()), this.font.width(EditMode.ADVANCED.displayName()));
        this.editModeButton = addRenderableWidget(CycleButton.builder(EditMode::displayName)
                .withValues(EditMode.values())
                .withInitialValue(ClientConfig.EDIT_MODE.get())
                .displayOnlyValue()
                .create(0, 0, editModeWidth, BUTTON_HEIGHT, Component.translatable("rpghealthbar.config.editMode"), (button, value) -> {
                    // The width rows change between presets and Edit in HUD Editor buttons.
                    ClientConfig.set(ClientConfig.EDIT_MODE, value);
                    refresh();
                }));
        this.itemNameButton = addRenderableWidget(itemNameButton());
        this.hudEditorButton = addRenderableWidget(hudEditorButton());
        repositionElements();
    }

    private Button itemNameButton() {
        return Button.builder(Component.translatable("rpghealthbar.config.itemName"), button -> this.minecraft.setScreen(new ItemNameScreen(this)))
                .size(0, BUTTON_HEIGHT)
                .build();
    }

    private Button hudEditorButton() {
        return Button.builder(Component.translatable("rpghealthbar.config.moveHud"), button -> this.minecraft.setScreen(new HudEditScreen(this)))
                .size(0, BUTTON_HEIGHT)
                .build();
    }

    /**
     * Coming back from the HUD Editor and the like: the Compatibility notes may have changed (see
     * CompatNotes).
     */
    @Override
    public void added() {
        super.added();
        refresh();
    }

    /** Fills the rows again, keeping the scroll position. */
    private void refresh() {
        if (this.list != null) {
            double scroll = this.list.getScrollAmount();
            rebuildOptions();
            repositionElements();
            this.list.setScrollAmount(scroll);
        }
    }

    /**
     * The notes, each wrapped to the list's width, laid out one after another with the same gap
     * between them, then split over as many rows as they need. Laying them out together keeps the
     * gaps even at any width, instead of each note rounding up to whole rows.
     */
    private void addNotes(OptionList list, List<Component> notes, List<Integer> colors) {
        List<NoteLine> lines = new ArrayList<>();
        // The first line sits where a one-line note centered in a row would.
        int y = (BUTTON_HEIGHT - this.font.lineHeight) / 2 + 1;
        for (int i = 0; i < notes.size(); i++) {
            if (i > 0) {
                y += BETWEEN_NOTES;
            }
            // Mod names are colored, except in a problem note, which stays all red.
            Component text = colors.get(i) == COMPAT_PROBLEM_COLOR ? notes.get(i) : ManaSource.colorNames(notes.get(i));
            for (FormattedCharSequence line : this.font.split(text, list.getRowWidth() - NOTE_INDENT)) {
                lines.add(new NoteLine(line, y, colors.get(i)));
                y += this.font.lineHeight;
            }
        }
        int rows = Math.max(1, Mth.positiveCeilDiv(y + NoteRow.BOTTOM, ROW_HEIGHT));
        for (int row = 0; row < rows; row++) {
            list.addEntry(new NoteRow(lines, row));
        }
    }

    /** Adds the rows again, showing the settings' current values. */
    private void rebuildOptions() {
        if (this.list != null) {
            this.list.clear();
            addOptions(this.list);
        }
    }

    private void addOptions(OptionList list) {
        // Compatibility notes: a + button and its label open them; a supported mod that's too
        // old, or that couldn't be read, is listed, otherwise a line says all is well.
        List<CompatNotes.Note> notes = CompatNotes.notes();
        list.addEntry(new CompatRow(notes.size(), this.compatOpen, () -> {
            this.compatOpen = !this.compatOpen;
            rebuildOptions();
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
        this.notesRowWidth = list.getRowWidth();

        Component enabled = Component.translatable("rpghealthbar.config.enabled.on");
        Component disabled = Component.translatable("rpghealthbar.config.enabled.off");
        Component modState = Component.translatable("rpghealthbar.config.enabled");
        // As wide as its text with either value, so it doesn't change size when clicked.
        int toggleWidth = TOGGLE_PADDING * 2 + Math.max(
                this.font.width(CommonComponents.optionNameValue(modState, enabled)), this.font.width(CommonComponents.optionNameValue(modState, disabled)));
        list.addEntry(new WidgetRow(null, CycleButton.booleanBuilder(enabled, disabled)
                .withInitialValue(ClientConfig.ENABLED.get())
                .create(0, 0, toggleWidth, BUTTON_HEIGHT, modState, (button, value) -> ClientConfig.set(ClientConfig.ENABLED, value)))
                .described(description("enabled", "on", "off")));

        list.addEntry(new Header(Component.translatable("rpghealthbar.config.section.armorHunger"),
                survivalDetected(), NOTE_COLOR));
        // Each click cycles Vanilla → Bar → Hidden.
        // A bar's size row comes and goes with the mode, so changing it refills the rows.
        list.addEntry(option("armorMode", new HalfBarMode[] {HalfBarMode.VANILLA, HalfBarMode.BAR, HalfBarMode.HIDDEN}, ClientConfig.ARMOR_MODE.get(), HalfBarMode::displayName, mode -> {
            ClientConfig.set(ClientConfig.ARMOR_MODE, mode);
            refresh();
        }, "vanilla", "bar", "hidden"));
        addSizeRow(list, "armor", ClientConfig.ARMOR_MODE.get() == HalfBarMode.BAR, false);
        list.addEntry(option("hungerMode", HalfBarMode.values(), ClientConfig.HUNGER_MODE.get(), HalfBarMode::displayName, mode -> {
            ClientConfig.set(ClientConfig.HUNGER_MODE, mode);
            refresh();
        }, "vanilla", "bar", "vertical", "hidden"));
        addSizeRow(list, "hunger", ClientConfig.HUNGER_MODE.get() == HalfBarMode.BAR, ClientConfig.HUNGER_MODE.get() == HalfBarMode.VERTICAL);
        if (ThirstCompat.isAvailable()) {
            list.addEntry(option("thirstMode", ThirstMode.values(), ClientConfig.THIRST_MODE.get(), ThirstMode::displayName, mode -> {
                ClientConfig.set(ClientConfig.THIRST_MODE, mode);
                refresh();
            }, "vanilla", "bar", "vertical", "hidden"));
            addSizeRow(list, "thirst", ClientConfig.THIRST_MODE.get() == ThirstMode.BAR, ClientConfig.THIRST_MODE.get() == ThirstMode.VERTICAL);
        }
        list.addEntry(option("airPosition", AirPosition.values(), ClientConfig.AIR_POSITION, AirPosition::displayName, "above", "below"));

        list.addEntry(new Header(Component.translatable("rpghealthbar.config.section.health"), null, NOTE_COLOR));
        list.addEntry(option("healthUnit", HealthUnit.values(), ClientConfig.HEALTH_UNIT, HealthUnit::displayName, "hp", "hearts"));
        list.addEntry(option("absorptionDisplay", AbsorptionDisplay.values(), ClientConfig.ABSORPTION_DISPLAY, AbsorptionDisplay::displayName, "separate", "combined", "separate_right"));
        list.addEntry(textOption("healthText", ClientConfig.healthText(), ClientConfig.HEALTH_TEXT, ClientConfig.SHOW_HEALTH_TEXT));
        list.addEntry(widthOption("healthSize", ClientConfig.HEALTH_SIZE));

        // The header names the mana mods found; each one's options are listed only with that mod.
        List<ManaSource> manaMods = Arrays.stream(ManaSource.values()).filter(ManaSource::available).toList();
        list.addEntry(new Header(Component.translatable("rpghealthbar.config.section.mana"), manaDetected(manaMods), IRONS_NOTE_COLOR));
        for (ManaSource source : manaMods) {
            list.addEntry(textOption(source.textKey(), source.text(), source.textValue(), source.legacyTextShown()));
            list.addEntry(widthOption(source.sizeKey(), source.size()));
            if (source.bubblesValue() != null) {
                list.addEntry(option("arsManaBubbles", new Boolean[]{true, false}, source.bubblesValue(),
                        on -> Component.translatable("rpghealthbar.config.arsManaBubbles." + (on ? "on" : "off")), "on", "off"));
            }
        }

        list.addEntry(new Header(Component.translatable("rpghealthbar.config.section.xp"), null, NOTE_COLOR));
        list.addEntry(option("xpBar", XpBarMode.values(), ClientConfig.xpBar(), XpBarMode::displayName, mode -> {
            ClientConfig.set(ClientConfig.XP_BAR, mode);
            // The choice replaces a Hidden saved before this option existed.
            if (!ClientConfig.XP_BAR_SHOWN.get()) {
                ClientConfig.set(ClientConfig.XP_BAR_SHOWN, true);
            }
            refresh();
        }, "shown", "level_only", "hidden"));
        // Without a level there's no place for it to set, so it's greyed out.
        list.addEntry(option("levelText", LevelText.values(), ClientConfig.LEVEL_TEXT, LevelText::displayName, "center", "left", "right")
                .active(ClientConfig.xpBar() != XpBarMode.HIDDEN));
        // Listed whatever XP Bar is on, as the jump bar has this width too.
        list.addEntry(widthOption("xpWidth", ClientConfig.XP_SIZE));

        if (!this.buttonsUnderPreview) {
            list.addEntry(new Header(Component.translatable("rpghealthbar.config.section.positioning"), null, NOTE_COLOR));
            list.addEntry(new WidgetRow(null, itemNameButton(), hudEditorButton()).described(description("itemName"), hudEditorTooltip()));
        }
    }

    /**
     * A bar's width: Full or Half in Simple edit mode; in Advanced, a button that opens the HUD
     * Editor, where the bar's ends are dragged.
     */
    private WidgetRow widthOption(String key, @Nullable ModConfigSpec.EnumValue<BarSize> preset) {
        if (preset == null || BarWidths.advanced()) {
            return widthRow(key);
        }
        return option(key, BarSize.values(), preset, BarSize::displayName, "full", "half");
    }

    /**
     * Advanced mode only: the armor, hunger or thirst bar's width, or an upright one's height. There's
     * none for icons, which can't be resized, and Simple mode has no presets for these.
     */
    private void addSizeRow(OptionList list, String stat, boolean bar, boolean upright) {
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
                Button.builder(Component.translatable("rpghealthbar.config.editInHudEditor"), button -> this.minecraft.setScreen(editorFor(key)))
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
            return HudEditScreen.inView(this, true);
        }
        return key.startsWith("hunger") || key.startsWith("thirst") ? HudEditScreen.inView(this, false) : new HudEditScreen(this);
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
    private static Component hudEditorTooltip() {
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
    private static <T> WidgetRow option(String key, T[] values, ModConfigSpec.ConfigValue<T> value, Function<T, Component> displayName,
                                        String... tooltipValues) {
        return option(key, values, value.get(), displayName, newValue -> ClientConfig.set(value, newValue), tooltipValues);
    }

    /**
     * A "Name: [value]" row; {@code tooltipValues} name each value's paragraph in the hover text,
     * the default first.
     */
    private static <T> WidgetRow option(String key, T[] values, T current, Function<T, Component> displayName, Consumer<T> onChange,
                                        String... tooltipValues) {
        Component name = Component.translatable("rpghealthbar.config." + key);
        return new WidgetRow(label(key), CycleButton.builder(displayName)
                .withValues(values)
                .withInitialValue(current)
                .displayOnlyValue()
                .create(0, 0, VALUE_WIDTH, BUTTON_HEIGHT, name, (button, newValue) -> onChange.accept(newValue)))
                .described(description(key, tooltipValues));
    }

    private static List<ModConfigSpec.ConfigValue<?>> edited() {
        List<ModConfigSpec.ConfigValue<?>> edited = new ArrayList<>(List.of(ClientConfig.ENABLED, ClientConfig.ARMOR_MODE,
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
    private static WidgetRow textOption(String key, BarText current, ModConfigSpec.EnumValue<BarText> value, @Nullable ModConfigSpec.BooleanValue legacyShown) {
        return option(key, BarText.values(), current, BarText::displayName, text -> {
            ClientConfig.set(value, text);
            if (legacyShown != null && !legacyShown.get()) {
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

    private static Component description(String option, String... values) {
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

    @Override
    protected void repositionElements() {
        this.layout.arrangeElements();
        if (this.list == null || this.previewButton == null || this.itemNameButton == null || this.hudEditorButton == null) {
            return;
        }
        this.previewButton.setPosition(this.width / 2 + this.font.width(this.title) / 2 + TITLE_GAP,
                (this.layout.getHeaderHeight() - BUTTON_HEIGHT) / 2);
        this.previewButton.update();
        if (this.editModeButton != null) {
            this.editModeButton.setPosition(this.width - EDIT_MODE_MARGIN - this.editModeButton.getWidth(), (this.layout.getHeaderHeight() - BUTTON_HEIGHT) / 2);
        }
        // The preview and the hovered option's description go left of the list. The list is placed
        // as if centered together with a column of a set width, so it stays put whatever the
        // settings and the screen's shape.
        int listWidth = PREVIEW_ROW_WIDTH + LIST_SIDE * 2;
        int room = this.width - listWidth - PREVIEW_GAP - PREVIEW_MARGIN * 2;
        int reserved = Math.min(room, ConfigPreview.reservedWidth());
        this.list.screenWidth = this.width;
        this.previewHeight = 0;
        boolean buttonsUnderPreview = false;
        if (ClientConfig.SHOW_PREVIEW.get() && room >= ConfigPreview.leastWidth() * MIN_PREVIEW_SCALE) {
            int left = (this.width - reserved - PREVIEW_GAP - listWidth) / 2;
            int listX = left + reserved + PREVIEW_GAP;
            // In the middle of the space beside the rows, not up against them.
            this.previewX = (listX + LIST_SIDE) / 2;
            this.sideWidth = listX + LIST_SIDE - PREVIEW_MARGIN * 2;
            // As tall as the screen is when shrunk to the column's width, if there's room for that.
            this.previewHeight = Math.min(Math.round(this.layout.getContentHeight() * PREVIEW_HEIGHT_SHARE), this.sideWidth * this.height / this.width + PREVIEW_MARGIN);
            this.previewY = this.layout.getHeaderHeight() + this.previewHeight / 2;
            int underPreview = this.layout.getHeaderHeight() + this.previewHeight;
            this.descriptionY = underPreview + BUTTON_HEIGHT + DESCRIPTION_TOP;
            buttonsUnderPreview = descriptionRoom() >= DESCRIPTION_MIN_HEIGHT;
            if (buttonsUnderPreview) {
                placeSideButtons(underPreview);
            } else {
                this.descriptionY = underPreview + DESCRIPTION_TOP;
            }
            this.list.rowWidth = PREVIEW_ROW_WIDTH;
            this.list.updateSizeAndPosition(listWidth, this.layout.getContentHeight(), this.layout.getHeaderHeight());
            this.list.setX(listX);
        } else {
            this.sideWidth = 0;
            this.list.rowWidth = ROW_WIDTH;
            this.list.updateSize(this.width, this.layout);
        }
        this.itemNameButton.visible = buttonsUnderPreview;
        this.hudEditorButton.visible = buttonsUnderPreview;
        boolean buttonsMoved = buttonsUnderPreview != this.buttonsUnderPreview;
        this.buttonsUnderPreview = buttonsUnderPreview;
        // The notes are wrapped to the row width, which changes with the preview, and the list has
        // the two buttons when they aren't under it.
        if (buttonsMoved || this.compatOpen && this.list.getRowWidth() != this.notesRowWidth) {
            double scroll = this.list.getScrollAmount();
            rebuildOptions();
            this.list.setScrollAmount(scroll);
        }
    }

    /** Item Name and HUD Editor side by side at {@code y}, as wide as the preview above them. */
    private void placeSideButtons(int y) {
        int preview = ConfigPreview.width(this.width, this.height, this.sideWidth, this.previewHeight - PREVIEW_MARGIN);
        int width = Math.min(this.sideWidth, Mth.clamp(preview, SIDE_BUTTONS_MIN_WIDTH, ROW_WIDTH));
        int each = (width - BUTTON_GAP) / 2;
        int left = this.previewX - width / 2;
        this.itemNameButton.setWidth(each);
        this.itemNameButton.setPosition(left, y);
        this.hudEditorButton.setWidth(each);
        this.hudEditorButton.setPosition(left + width - each, y);
    }

    /** The height left for a description, down to the footer. */
    private int descriptionRoom() {
        return this.height - this.layout.getFooterHeight() - DESCRIPTION_BOTTOM - this.descriptionY;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        boolean side = this.sideWidth > 0;
        // Set every frame: a clicked button drops its tooltip, and the column comes and goes.
        if (this.list != null) {
            this.list.showTooltips(!side);
        }
        if (this.editModeButton != null) {
            this.editModeButton.setTooltip(side ? null : this.editModeTooltip);
        }
        if (this.previewButton != null) {
            this.previewButton.setTooltip(side ? null : this.previewButton.tooltip);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
        if (this.editModeButton != null && this.previewButton != null) {
            // Left out on a narrow window, where it would run into the title.
            Component label = Component.translatable("rpghealthbar.config.editMode").append(":");
            int labelX = this.editModeButton.getX() - TITLE_GAP / 2 - this.font.width(label);
            if (labelX >= this.previewButton.getX() + this.previewButton.getWidth() + TITLE_GAP) {
                graphics.drawString(this.font, label, labelX, this.editModeButton.getY() + (BUTTON_HEIGHT - 8) / 2, LABEL_COLOR);
            }
        }
        if (this.previewHeight > 0) {
            ConfigPreview.draw(graphics, this.font, this.previewX, this.previewY, this.sideWidth,
                    this.previewHeight - PREVIEW_MARGIN);
        }
        if (side) {
            drawDescription(graphics, mouseX, mouseY);
        }
    }

    /**
     * What the option under the mouse, or reached with the keyboard, does, under the preview and its buttons.
     * Anywhere on an option's row counts.
     */
    private void drawDescription(GuiGraphics graphics, int mouseX, int mouseY) {
        Component text = buttonDescription(mouseX, mouseY);
        if (text == null && this.list != null) {
            text = this.list.description(mouseX, mouseY);
        }
        if (text == null) {
            return;
        }
        int width = Math.min(this.sideWidth, DESCRIPTION_MAX_WIDTH);
        int room = descriptionRoom();
        // Shrunk until it fits above the footer.
        float scale = 1.0F;
        List<FormattedCharSequence> lines = this.font.split(text, width);
        while (lines.size() * this.font.lineHeight * scale > room && scale > 0.5F) {
            scale -= 0.05F;
            lines = this.font.split(text, (int) (width / scale));
        }
        graphics.pose().pushPose();
        graphics.pose().translate(this.previewX - width / 2, this.descriptionY, 0);
        graphics.pose().scale(scale, scale, 1);
        for (int i = 0; i < lines.size(); i++) {
            graphics.drawString(this.font, lines.get(i), 0, i * this.font.lineHeight, LABEL_COLOR);
        }
        graphics.pose().popPose();
    }

    /** The description of a button outside the list, under the mouse or focused, or null. */
    @Nullable
    private Component buttonDescription(int mouseX, int mouseY) {
        if (isPointedAt(this.previewButton, mouseX, mouseY)) {
            return Component.translatable("rpghealthbar.config.preview.tooltip." + (ClientConfig.SHOW_PREVIEW.get() ? "on" : "off"));
        }
        if (isPointedAt(this.editModeButton, mouseX, mouseY)) {
            return description("editMode", "simple", "advanced");
        }
        if (isPointedAt(this.itemNameButton, mouseX, mouseY)) {
            return description("itemName");
        }
        if (isPointedAt(this.hudEditorButton, mouseX, mouseY)) {
            return hudEditorTooltip();
        }
        return null;
    }

    /** Whether {@code widget} is under the mouse, or reached with the keyboard. */
    private boolean isPointedAt(@Nullable AbstractWidget widget, int mouseX, int mouseY) {
        return widget != null && widget.visible
                && (widget.isMouseOver(mouseX, mouseY) || this.minecraft.getLastInputType().isKeyboard() && getFocused() == widget);
    }

    /** Keeps the changes. */
    private void save() {
        this.opened.clear();
        this.minecraft.setScreen(this.parent);
    }

    /**
     * Back to Mods and Esc. With unsaved changes, asks whether to keep them: Yes saves, No puts
     * back the settings as they were when the screen opened, and Esc stays on this screen.
     */
    @Override
    public void onClose() {
        boolean changed = this.opened.entrySet().stream().anyMatch(entry -> !entry.getKey().get().equals(entry.getValue()));
        if (!changed) {
            this.minecraft.setScreen(this.parent);
            return;
        }
        this.minecraft.setScreen(new ConfirmScreen(save -> {
            if (save) {
                save();
            } else {
                this.opened.forEach((value, opened) -> restore(value, opened));
                this.minecraft.setScreen(this.parent);
            }
        }, Component.translatable("rpghealthbar.config.unsaved.title"), Component.translatable("rpghealthbar.config.unsaved.message")) {
            @Override
            public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
                if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                    this.minecraft.setScreen(RpgConfigScreen.this);
                    return true;
                }
                return super.keyPressed(keyCode, scanCode, modifiers);
            }
        });
    }

    /**
     * Reset to Defaults: asks first. Yes puts every setting back to its default and saves it, HUD
     * position and item name height included; No, or Esc, leaves them.
     */
    private void confirmReset() {
        this.minecraft.setScreen(new ConfirmScreen(reset -> {
            if (reset) {
                ClientConfig.resetToDefaults();
                for (ModConfigSpec.ConfigValue<?> value : EDITED) {
                    this.opened.put(value, value.get());
                }
                if (this.editModeButton != null) {
                    this.editModeButton.setValue(ClientConfig.EDIT_MODE.get());
                }
                rebuildOptions();
                if (this.list != null) {
                    this.list.setScrollAmount(0);
                }
            }
            this.minecraft.setScreen(this);
        }, Component.translatable("rpghealthbar.config.reset.title"), Component.translatable("rpghealthbar.config.reset.message")));
    }

    @SuppressWarnings("unchecked")
    private static <T> void restore(ModConfigSpec.ConfigValue<T> value, Object opened) {
        if (!value.get().equals(opened)) {
            ClientConfig.set(value, (T) opened);
        }
    }

    /**
     * Beside the title: shows or hides the preview. An eye, in the style of vanilla's Blindness
     * icon, with a red slash over it while the preview is off.
     */
    private static class PreviewButton extends Button {
        /** The eye, one character a pixel: outline, white, shade, iris, pupil, highlight; '.' is clear. */
        private static final String[] EYE = {
                "......LLLLLL......",
                "....LLEEEEEELL....",
                "...LEEEKHHKEEEL...",
                "..LEEEKHHHHKEEEL..",
                ".LEEEEHHJHHHEEEEL.",
                ".LDEEEHHHHHHEEEDL.",
                "..LDEEKHHHHKEEDL..",
                "...LDDDKHHKDDDL...",
                "....LLDDDDDDLL....",
                "......LLLLLL......",
        };
        private static final int ICON_SIZE = 18;
        private static final int SLASH_COLOR = 0xFFFF0606;
        private static final int SLASH_SHADOW = 0xFFC80404;
        private static final int SLASH_INSET = 3;

        private Tooltip tooltip;

        PreviewButton(OnPress onPress) {
            super(0, 0, BUTTON_HEIGHT, BUTTON_HEIGHT, Component.empty(), onPress, DEFAULT_NARRATION);
            update();
        }

        /** Matches the label, read by narration, and the tooltip to the setting. */
        void update() {
            String state = ClientConfig.SHOW_PREVIEW.get() ? "on" : "off";
            setMessage(Component.translatable("rpghealthbar.config.preview." + state));
            this.tooltip = Tooltip.create(Component.translatable("rpghealthbar.config.preview.tooltip." + state));
        }

        /** The icon in place of the text. */
        @Override
        public void renderString(GuiGraphics graphics, Font font, int color) {
            int x = getX() + (this.width - ICON_SIZE) / 2;
            int y = getY() + (this.height - ICON_SIZE) / 2;
            int eyeTop = y + (ICON_SIZE - EYE.length) / 2;
            for (int row = 0; row < EYE.length; row++) {
                for (int column = 0; column < ICON_SIZE; column++) {
                    int pixel = eyeColor(EYE[row].charAt(column));
                    if (pixel != 0) {
                        graphics.fill(x + column, eyeTop + row, x + column + 1, eyeTop + row + 1, pixel);
                    }
                }
            }
            if (!ClientConfig.SHOW_PREVIEW.get()) {
                // Top left to bottom right, two pixels wide with a darker edge.
                for (int i = SLASH_INSET; i < ICON_SIZE - SLASH_INSET; i++) {
                    graphics.fill(x + i, y + i, x + i + 1, y + i + 1, SLASH_COLOR);
                    graphics.fill(x + i + 1, y + i, x + i + 2, y + i + 1, SLASH_SHADOW);
                }
            }
        }

        private static int eyeColor(char pixel) {
            return switch (pixel) {
                case 'L' -> 0xFF121C29;
                case 'E' -> 0xFFFFFFFF;
                case 'D' -> 0xFF9ABBB7;
                case 'K' -> 0xFF506B68;
                case 'H' -> 0xFF212121;
                case 'J' -> 0xFFE7E7E7;
                default -> 0;
            };
        }
    }

    /**
     * The options. With the preview shown it covers only the right of the screen, but its
     * background and the lines above and below it still span the whole width, around the preview too.
     */
    private static class OptionList extends ContainerObjectSelectionList<Row> {
        private int rowWidth = ROW_WIDTH;
        private int screenWidth;

        OptionList(Minecraft minecraft, int width, HeaderAndFooterLayout layout) {
            super(minecraft, width, layout.getContentHeight(), layout.getHeaderHeight(), ROW_HEIGHT);
            this.centerListVertically = false;
            this.screenWidth = width;
        }

        @Override
        protected void renderListBackground(GuiGraphics graphics) {
            RenderSystem.enableBlend();
            ResourceLocation texture = this.minecraft.level == null ? MENU_LIST_BACKGROUND : INWORLD_MENU_LIST_BACKGROUND;
            graphics.blit(texture, 0, getY(), this.screenWidth, getBottom() + (int) getScrollAmount(), this.screenWidth, getHeight(), 32, 32);
            RenderSystem.disableBlend();
        }

        @Override
        protected void renderListSeparators(GuiGraphics graphics) {
            RenderSystem.enableBlend();
            ResourceLocation header = this.minecraft.level == null ? Screen.HEADER_SEPARATOR : Screen.INWORLD_HEADER_SEPARATOR;
            ResourceLocation footer = this.minecraft.level == null ? Screen.FOOTER_SEPARATOR : Screen.INWORLD_FOOTER_SEPARATOR;
            graphics.blit(header, 0, getY() - 2, 0, 0, this.screenWidth, 2, 32, 2);
            graphics.blit(footer, 0, getBottom(), 0, 0, this.screenWidth, 2, 32, 2);
            RenderSystem.disableBlend();
        }

        @Override
        public int addEntry(Row row) {
            return super.addEntry(row);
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

        /** Gives every widget its description as a tooltip, or takes the tooltips away. */
        void showTooltips(boolean shown) {
            for (Row row : children()) {
                if (row instanceof WidgetRow widgetRow) {
                    widgetRow.showTooltips(shown);
                }
            }
        }

        /** Removes every row, so they can be added again with fresh values. */
        void clear() {
            clearEntries();
        }

        @Override
        public int getRowWidth() {
            return this.rowWidth;
        }
    }

    private abstract static class Row extends ContainerObjectSelectionList.Entry<Row> {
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
            graphics.drawString(font, this.name, x, textTop, HEADER_COLOR);
            if (this.note != null) {
                graphics.drawString(font, this.note, x + font.width(this.name) + NOTE_GAP, textTop, this.noteColor);
            }
            graphics.fill(left, textTop + 11, left + width, textTop + 12, DIVIDER_COLOR);
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return List.of();
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return List.of();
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
            graphics.drawString(Minecraft.getInstance().font, this.label, this.labelLeft, top + (BUTTON_HEIGHT - 8) / 2, LABEL_COLOR);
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
                return true;
            }
            return false;
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return List.of(this.button);
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return List.of(this.button);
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
                    graphics.drawString(font, line.text(), left + NOTE_INDENT, top - rowTop + line.y(), line.color());
                }
            }
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return List.of();
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return List.of();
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
            this.widgets = List.of(widgets);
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
                graphics.drawString(Minecraft.getInstance().font, this.label, left, top + (BUTTON_HEIGHT - 8) / 2, LABEL_COLOR);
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
