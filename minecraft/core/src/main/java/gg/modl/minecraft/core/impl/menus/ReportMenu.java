package gg.modl.minecraft.core.impl.menus;

import dev.simplix.cirrus.actionhandler.ActionHandlers;
import dev.simplix.cirrus.item.CirrusItem;
import dev.simplix.cirrus.item.CirrusItemType;
import dev.simplix.cirrus.menu.CirrusInventoryType;
import dev.simplix.cirrus.menus.SimpleMenu;
import dev.simplix.cirrus.model.CallResult;
import dev.simplix.cirrus.text.CirrusChatElement;
import gg.modl.minecraft.api.AbstractPlayer;
import gg.modl.minecraft.api.http.ModlHttpClient;
import gg.modl.minecraft.core.Platform;
import gg.modl.minecraft.core.PluginServices;
import gg.modl.minecraft.core.config.ReportGuiConfig;
import gg.modl.minecraft.core.impl.menus.util.MenuItems;
import gg.modl.minecraft.core.locale.LocaleManager;
import gg.modl.minecraft.core.service.ChatMessageCache;
import gg.modl.minecraft.core.service.ReplayService;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import static gg.modl.minecraft.core.util.Java8Collections.listOf;
import static gg.modl.minecraft.core.util.Java8Collections.mapOf;

/**
 * Clean 2-part report GUI:
 *   1. Landing screen (3 rows): Chat Report (left) vs Game Report (right) + target head + info/close.
 *   2. Category screen (3 rows, or 4 rows if >7 items): Auto-centered localized reasons + Back button.
 */
public class ReportMenu extends SimpleMenu {
    static final int CHAT_REPORT_SLOT = 11;
    static final int GAME_REPORT_SLOT = 15;
    static final int CLOSE_SLOT = 22;
    static final int INFO_SLOT = 26;
    static final int BACK_SLOT = 22;
    private static final int[] TWO_ROW_SLOTS = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25};

    public enum Section {
        LANDING,
        CHAT,
        GAME
    }

    private final AbstractPlayer reporter, target;
    private final ModlHttpClient httpClient;
    private final LocaleManager locale;
    private final Platform platform;
    private final ReportGuiConfig guiConfig;
    private final ChatMessageCache chatMessageCache;
    private final ReportMenuText text;
    private final Section section;

    public ReportMenu(AbstractPlayer reporter, AbstractPlayer target, ModlHttpClient httpClient,
                      LocaleManager locale, Platform platform,
                      ReportGuiConfig guiConfig, ChatMessageCache chatMessageCache) {
        this(reporter, target, httpClient, locale, platform, guiConfig, chatMessageCache, Section.LANDING);
    }

    public ReportMenu(AbstractPlayer reporter, AbstractPlayer target, ModlHttpClient httpClient,
                      LocaleManager locale, Platform platform,
                      ReportGuiConfig guiConfig, ChatMessageCache chatMessageCache, @Nullable Section section) {
        super();
        this.reporter = reporter;
        this.target = target;
        this.httpClient = httpClient;
        this.locale = locale;
        this.platform = platform;
        this.guiConfig = guiConfig;
        this.chatMessageCache = chatMessageCache;
        this.text = new ReportMenuText(locale);
        this.section = section == null ? Section.LANDING : section;

        if (this.section == Section.CHAT) {
            title("Chat Report - " + target.getUsername());
        } else if (this.section == Section.GAME) {
            title("Game Report - " + target.getUsername());
        } else {
            title(locale.getMessage("messages.report_gui_title", mapOf("player", target.getUsername())));
        }
        buildMenu();
    }

    private void buildMenu() {
        if (section == Section.LANDING) {
            type(CirrusInventoryType.GENERIC_9X3);
            fillBorder(3);
            buildLandingMenu();
        } else {
            buildCategoryMenu(section == Section.CHAT);
        }
    }

    private void fillBorder(int rows) {
        CirrusItem filler = CirrusItem.of(
                CirrusItemType.of("minecraft:black_stained_glass_pane"),
                CirrusChatElement.ofLegacyText(" ")
        );
        int totalSlots = rows * 9;
        for (int slot = 0; slot < totalSlots; slot++) {
            int row = slot / 9;
            int col = slot % 9;
            if (row == 0 || row == rows - 1 || col == 0 || col == 8) {
                set(filler.slot(slot));
            }
        }
    }

    private void buildLandingMenu() {
        CirrusItem headItem = MenuItems.playerHead(
                "§fReporting §b" + target.getUsername(),
                listOf(
                        "§7Choose a report type below.",
                        "",
                        "§8False reports may result in punishment."
                )
        );
        String texture = PluginServices.cache().getSkinTexture(target.getUuid());
        if (texture != null) headItem = headItem.texture(texture);
        set(headItem.slot(4));

        set(CirrusItem.of(
                CirrusItemType.of("minecraft:writable_book"),
                CirrusChatElement.ofLegacyText("§d§lChat Report"),
                MenuItems.lore(
                        "§7Spam, toxicity, harassment, hate speech,",
                        "§7advertising, or chat abuse.",
                        "",
                        "§fOffers to attach recent chat logs.",
                        "",
                        "§e▸ Click to select reason"
                )
        ).slot(CHAT_REPORT_SLOT).actionHandler("open_chat"));

        set(CirrusItem.of(
                CirrusItemType.of("minecraft:diamond_sword"),
                CirrusChatElement.ofLegacyText("§c§lGame Report"),
                MenuItems.lore(
                        "§7Cheating, hacking, exploiting, duping,",
                        "§7griefing, or unfair gameplay.",
                        "",
                        "§e▸ Click to select reason"
                )
        ).slot(GAME_REPORT_SLOT).actionHandler("open_game"));

        set(MenuItems.localized(CirrusItemType.BARRIER, "messages.report_close", "messages.report_close_lore")
                .slot(CLOSE_SLOT).actionHandler("close"));

        ReportGuiConfig.InfoConfig infoConfig = guiConfig.getInfoConfig();
        if (infoConfig != null) {
            set(CirrusItem.of(
                    CirrusItemType.of(infoConfig.getItem()),
                    CirrusChatElement.ofLegacyText(text.infoTitle(infoConfig)),
                    MenuItems.lore(text.infoLore(infoConfig))
            ).slot(INFO_SLOT));
        }
    }

    private void buildCategoryMenu(boolean chatOnly) {
        List<ReportGuiConfig.ReportSlotConfig> slots = collectSlots(chatOnly);
        boolean extended = slots.size() > 7;
        type(extended ? CirrusInventoryType.GENERIC_9X4 : CirrusInventoryType.GENERIC_9X3);
        fillBorder(extended ? 4 : 3);

        String headerLabel = chatOnly
                ? "§d§lChat Report §8• §f" + target.getUsername()
                : "§c§lGame Report §8• §f" + target.getUsername();
        CirrusItem headItem = MenuItems.playerHead(headerLabel, listOf("§7Select the matching reason below."));
        String texture = PluginServices.cache().getSkinTexture(target.getUuid());
        if (texture != null) headItem = headItem.texture(texture);
        set(headItem.slot(4));

        int[] positions = extended ? TWO_ROW_SLOTS : centeredRowPositions(slots.size());
        for (int i = 0; i < slots.size() && i < positions.length; i++) {
            set(createCategoryItem(slots.get(i), chatOnly).slot(positions[i]));
        }

        set(MenuItems.backButton().slot(extended ? 31 : BACK_SLOT));
    }

    private List<ReportGuiConfig.ReportSlotConfig> collectSlots(boolean chatOnly) {
        List<ReportGuiConfig.ReportSlotConfig> result = new ArrayList<>();
        for (int configSlot = 1; configSlot <= 14; configSlot++) {
            ReportGuiConfig.ReportSlotConfig slotConfig = guiConfig.getSlot(configSlot);
            if (slotConfig == null || !slotConfig.isEnabled()) continue;
            if (slotConfig.isChatReport() == chatOnly) {
                result.add(slotConfig);
            }
        }
        return result;
    }

    private static int[] centeredRowPositions(int count) {
        switch (count) {
            case 1: return new int[]{13};
            case 2: return new int[]{11, 15};
            case 3: return new int[]{11, 13, 15};
            case 4: return new int[]{10, 12, 14, 16};
            case 5: return new int[]{11, 12, 13, 14, 15};
            case 6: return new int[]{10, 11, 12, 14, 15, 16};
            default: return new int[]{10, 11, 12, 13, 14, 15, 16};
        }
    }

    private CirrusItem createCategoryItem(ReportGuiConfig.ReportSlotConfig slotConfig, boolean chatOnly) {
        String titleColor = chatOnly ? "§d" : MenuItems.COLOR_RED;
        return CirrusItem.of(
                CirrusItemType.of(slotConfig.getItem()),
                CirrusChatElement.ofLegacyText(titleColor + text.title(slotConfig)),
                MenuItems.lore(text.lore(slotConfig))
        ).actionHandler("category_" + slotConfig.getSlotNumber());
    }

    @Override
    protected void registerActionHandlers() {
        registerActionHandler("close", click -> {
            click.clickedMenu().close();
        });

        registerActionHandler("open_chat", click -> {
            ActionHandlers.openMenu(new ReportMenu(
                    reporter, target, httpClient, locale, platform,
                    guiConfig, chatMessageCache, Section.CHAT
            )).handle(click);
            return CallResult.DENY_GRABBING;
        });

        registerActionHandler("open_game", click -> {
            ActionHandlers.openMenu(new ReportMenu(
                    reporter, target, httpClient, locale, platform,
                    guiConfig, chatMessageCache, Section.GAME
            )).handle(click);
            return CallResult.DENY_GRABBING;
        });

        registerActionHandler("back", click -> {
            ActionHandlers.openMenu(new ReportMenu(
                    reporter, target, httpClient, locale, platform,
                    guiConfig, chatMessageCache, Section.LANDING
            )).handle(click);
            return CallResult.DENY_GRABBING;
        });

        for (int configSlot = 1; configSlot <= 14; configSlot++) {
            ReportGuiConfig.ReportSlotConfig slotConfig = guiConfig.getSlot(configSlot);
            if (slotConfig == null || !slotConfig.isEnabled()) continue;

            final ReportGuiConfig.ReportSlotConfig finalSlot = slotConfig;
            registerActionHandler("category_" + configSlot, click -> {
                ReportData reportData = new ReportData(text.title(finalSlot), finalSlot.isChatReport());
                reportData.setReplayCapture(finalSlot.isReplayCapture() && replayOffered());

                if (reportData.hasEvidenceStep()) {
                    ActionHandlers.openMenu(new ReportChatLogMenu(
                            reporter, target, httpClient, locale, platform,
                            guiConfig, chatMessageCache, reportData
                    )).handle(click);
                } else {
                    ActionHandlers.openMenu(new ReportDetailsMenu(
                            reporter, target, httpClient, locale, platform,
                            guiConfig, chatMessageCache, reportData
                    )).handle(click);
                }

                return CallResult.DENY_GRABBING;
            });
        }
    }

    private boolean replayOffered() {
        ReplayService replays = PluginServices.replay();
        return replays != null && replays.offersCapture(target.getUuid());
    }
}
