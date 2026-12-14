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

import java.util.ArrayList;
import java.util.List;

import static gg.modl.minecraft.core.util.Java8Collections.listOf;
import static gg.modl.minecraft.core.util.Java8Collections.mapOf;

/**
 * Clean 2-part report GUI:
 *   1. Landing screen (3 rows): Chat Report (left) vs Game Report (right) + target player head.
 *   2. Category screen (3 rows): Auto-centered reasons for the chosen section + Back button.
 */
public class ReportMenu extends SimpleMenu {

    public enum Section {
        LANDING,
        CHAT,
        GAME
    }

    private final AbstractPlayer reporter, target;
    private final ModlHttpClient httpClient;
    private final LocaleManager locale;
    private final Platform platform;
    private final String panelUrl;
    private final ReportGuiConfig guiConfig;
    private final ChatMessageCache chatMessageCache;
    private final Section section;

    public ReportMenu(AbstractPlayer reporter, AbstractPlayer target, ModlHttpClient httpClient,
                      LocaleManager locale, Platform platform, String panelUrl,
                      ReportGuiConfig guiConfig, ChatMessageCache chatMessageCache) {
        this(reporter, target, httpClient, locale, platform, panelUrl, guiConfig, chatMessageCache, Section.LANDING);
    }

    public ReportMenu(AbstractPlayer reporter, AbstractPlayer target, ModlHttpClient httpClient,
                      LocaleManager locale, Platform platform, String panelUrl,
                      ReportGuiConfig guiConfig, ChatMessageCache chatMessageCache, Section section) {
        super();
        this.reporter = reporter;
        this.target = target;
        this.httpClient = httpClient;
        this.locale = locale;
        this.platform = platform;
        this.panelUrl = panelUrl;
        this.guiConfig = guiConfig;
        this.chatMessageCache = chatMessageCache;
        this.section = section == null ? Section.LANDING : section;

        if (this.section == Section.CHAT) {
            title("Chat Report - " + target.getUsername());
        } else if (this.section == Section.GAME) {
            title("Game Report - " + target.getUsername());
        } else {
            title(locale.getMessage("messages.report_gui_title", mapOf("player", target.getUsername())));
        }
        type(CirrusInventoryType.GENERIC_9X3);
        buildMenu();
    }

    private void buildMenu() {
        fillBorder();

        if (section == Section.LANDING) {
            buildLandingMenu();
        } else {
            buildCategoryMenu(section == Section.CHAT);
        }
    }

    private void fillBorder() {
        CirrusItem filler = CirrusItem.of(
                CirrusItemType.of("minecraft:black_stained_glass_pane"),
                CirrusChatElement.ofLegacyText(" ")
        );
        for (int slot = 0; slot < 27; slot++) {
            if (slot < 9 || slot >= 18 || slot == 9 || slot == 17) {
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
                        "§fAutomatically attaches recent chat logs.",
                        "",
                        "§e▸ Click to select reason"
                )
        ).slot(11).actionHandler("open_chat"));

        set(CirrusItem.of(
                CirrusItemType.of("minecraft:diamond_sword"),
                CirrusChatElement.ofLegacyText("§c§lGame Report"),
                MenuItems.lore(
                        "§7Cheating, hacking, exploiting, duping,",
                        "§7griefing, or unfair gameplay.",
                        "",
                        "§e▸ Click to select reason"
                )
        ).slot(15).actionHandler("open_game"));

        set(CirrusItem.of(
                CirrusItemType.BARRIER,
                CirrusChatElement.ofLegacyText(MenuItems.COLOR_RED + "Close"),
                MenuItems.lore(MenuItems.COLOR_GRAY + "Close this menu")
        ).slot(22).actionHandler("close"));
    }

    private void buildCategoryMenu(boolean chatOnly) {
        String headerLabel = chatOnly
                ? "§d§lChat Report §8• §f" + target.getUsername()
                : "§c§lGame Report §8• §f" + target.getUsername();
        CirrusItem headItem = MenuItems.playerHead(headerLabel, listOf("§7Select the matching reason below."));
        String texture = PluginServices.cache().getSkinTexture(target.getUuid());
        if (texture != null) headItem = headItem.texture(texture);
        set(headItem.slot(4));

        List<ReportGuiConfig.ReportSlotConfig> slots = collectSlots(chatOnly);
        int[] positions = centeredRowPositions(slots.size());
        for (int i = 0; i < slots.size() && i < positions.length; i++) {
            set(createCategoryItem(slots.get(i), chatOnly).slot(positions[i]));
        }

        set(CirrusItem.of(
                CirrusItemType.ARROW,
                CirrusChatElement.ofLegacyText("§eBack"),
                MenuItems.lore("§7Return to report categories")
        ).slot(22).actionHandler("back"));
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

    private CirrusItem createCategoryItem(ReportGuiConfig.ReportSlotConfig slotConfig, boolean chatReport) {
        String titleColor = chatReport ? "§d§l" : "§c§l";
        return CirrusItem.of(
                CirrusItemType.of(slotConfig.getItem()),
                CirrusChatElement.ofLegacyText(titleColor + slotConfig.getTitle()),
                MenuItems.lore(slotConfig.getDescription())
        ).actionHandler("category_" + slotConfig.getSlotNumber());
    }

    @Override
    protected void registerActionHandlers() {
        registerActionHandler("close", click -> {
            click.clickedMenu().close();
        });

        registerActionHandler("open_chat", click -> {
            ActionHandlers.openMenu(new ReportMenu(
                    reporter, target, httpClient, locale, platform, panelUrl,
                    guiConfig, chatMessageCache, Section.CHAT
            )).handle(click);
            return CallResult.DENY_GRABBING;
        });

        registerActionHandler("open_game", click -> {
            ActionHandlers.openMenu(new ReportMenu(
                    reporter, target, httpClient, locale, platform, panelUrl,
                    guiConfig, chatMessageCache, Section.GAME
            )).handle(click);
            return CallResult.DENY_GRABBING;
        });

        registerActionHandler("back", click -> {
            ActionHandlers.openMenu(new ReportMenu(
                    reporter, target, httpClient, locale, platform, panelUrl,
                    guiConfig, chatMessageCache, Section.LANDING
            )).handle(click);
            return CallResult.DENY_GRABBING;
        });

        for (int configSlot = 1; configSlot <= 14; configSlot++) {
            ReportGuiConfig.ReportSlotConfig slotConfig = guiConfig.getSlot(configSlot);
            if (slotConfig == null || !slotConfig.isEnabled()) continue;

            final ReportGuiConfig.ReportSlotConfig finalSlot = slotConfig;
            registerActionHandler("category_" + configSlot, click -> {
                ReportData reportData = new ReportData(finalSlot.getTitle(), finalSlot.isChatReport());

                if (finalSlot.isChatReport()) {
                    ActionHandlers.openMenu(new ReportChatLogMenu(
                            reporter, target, httpClient, locale, platform, panelUrl,
                            guiConfig, chatMessageCache, reportData
                    )).handle(click);
                } else {
                    ActionHandlers.openMenu(new ReportDetailsMenu(
                            reporter, target, httpClient, locale, platform, panelUrl,
                            guiConfig, chatMessageCache, reportData, this
                    )).handle(click);
                }

                return CallResult.DENY_GRABBING;
            });
        }
    }
}
