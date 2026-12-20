package gg.modl.minecraft.core.command;

import gg.modl.minecraft.api.AbstractPlayer;
import gg.modl.minecraft.core.Platform;
import gg.modl.minecraft.core.network.ModerationSessionService;
import org.jspecify.annotations.Nullable;
import revxrsal.commands.autocomplete.SuggestionProvider;
import revxrsal.commands.command.CommandActor;
import revxrsal.commands.node.ExecutionContext;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Predicate;

public final class PlayerQuerySuggestions {
    private PlayerQuerySuggestions() {
    }

    public static <A extends CommandActor> SuggestionProvider<A> onlinePlayerNames(final Platform platform,
                                                                                   final ModerationSessionService moderation) {
        return context -> onlinePlayerNames(
                platform.getOnlinePlayers(),
                hiddenFrom(platform, moderation, context.actor()),
                extractTypedPrefix(context));
    }

    static String extractTypedPrefix(@Nullable ExecutionContext<?> context) {
        if (context == null || context.input() == null) {
            return "";
        }
        String src = context.input().source();
        if (src == null || src.isEmpty()) {
            return "";
        }
        if (Character.isWhitespace(src.charAt(src.length() - 1))) {
            return "";
        }
        int lastSpace = src.lastIndexOf(' ');
        return lastSpace >= 0 ? src.substring(lastSpace + 1) : src;
    }

    private static Predicate<UUID> hiddenFrom(Platform platform, ModerationSessionService moderation, CommandActor viewer) {
        if (platform.isLocalConsole(viewer)) {
            return player -> false;
        }
        return hiddenFrom(moderation, viewer.uniqueId());
    }

    static Predicate<UUID> hiddenFrom(ModerationSessionService moderation, UUID viewer) {
        if (moderation.isInStaffMode(viewer)) {
            return player -> false;
        }
        return player -> !player.equals(viewer) && moderation.isVanished(player);
    }

    static List<String> onlinePlayerNames(@Nullable Collection<? extends AbstractPlayer> onlinePlayers,
                                          Predicate<UUID> hidden) {
        return onlinePlayerNames(onlinePlayers, hidden, "");
    }

    static List<String> onlinePlayerNames(@Nullable Collection<? extends AbstractPlayer> onlinePlayers,
                                          Predicate<UUID> hidden,
                                          @Nullable String prefix) {
        if (onlinePlayers == null || onlinePlayers.isEmpty()) {
            return Collections.emptyList();
        }

        String filter = prefix == null ? "" : prefix.trim().toLowerCase(Locale.ROOT);
        List<String> startsWith = new ArrayList<String>();
        List<String> contains = new ArrayList<String>();

        for (AbstractPlayer player : onlinePlayers) {
            if (player == null || !player.isOnline() || hidden.test(player.getUuid())) {
                continue;
            }

            String username = player.getUsername();
            if (username == null || username.isEmpty()) {
                continue;
            }

            if (filter.isEmpty()) {
                startsWith.add(username);
                continue;
            }

            String lower = username.toLowerCase(Locale.ROOT);
            if (lower.startsWith(filter) || (lower.startsWith(".") && lower.substring(1).startsWith(filter))) {
                startsWith.add(username);
            } else if (lower.contains(filter)) {
                contains.add(username);
            }
        }

        List<String> result = !startsWith.isEmpty() ? startsWith : contains;
        Collections.sort(result, String.CASE_INSENSITIVE_ORDER);
        return Collections.unmodifiableList(result);
    }
}
