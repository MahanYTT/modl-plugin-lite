package gg.modl.minecraft.core.command;

import gg.modl.minecraft.api.AbstractPlayer;
import gg.modl.minecraft.core.Platform;
import revxrsal.commands.autocomplete.SuggestionProvider;
import revxrsal.commands.command.CommandActor;
import revxrsal.commands.node.ExecutionContext;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class PlayerQuerySuggestions {
    private PlayerQuerySuggestions() {
    }

    public static <A extends CommandActor> SuggestionProvider<A> onlinePlayerNames(final Platform platform) {
        return context -> onlinePlayerNames(platform.getOnlinePlayers(), extractTypedPrefix(context));
    }

    static String extractTypedPrefix(ExecutionContext<?> context) {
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

    static List<String> onlinePlayerNames(Collection<? extends AbstractPlayer> onlinePlayers) {
        return onlinePlayerNames(onlinePlayers, "");
    }

    static List<String> onlinePlayerNames(Collection<? extends AbstractPlayer> onlinePlayers, String prefix) {
        if (onlinePlayers == null || onlinePlayers.isEmpty()) {
            return Collections.emptyList();
        }

        String filter = prefix == null ? "" : prefix.trim().toLowerCase(Locale.ROOT);
        List<String> startsWith = new ArrayList<String>();
        List<String> contains = new ArrayList<String>();

        for (AbstractPlayer player : onlinePlayers) {
            if (player == null || !player.isOnline()) {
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
        return result;
    }
}
