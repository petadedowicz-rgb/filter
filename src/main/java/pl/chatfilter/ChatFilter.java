package pl.chatfilter;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.*;
import java.util.concurrent.CopyOnWriteArraySet;

public class ChatFilter extends JavaPlugin implements Listener {

    private final Set<String> words = new CopyOnWriteArraySet<>();

    @Override
    public void onEnable() {
        words.addAll(getConfig().getStringList("slowa"));
        getServer().getPluginManager().registerEvents(this, this);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        return manageWords(sender, args);
    }

    @EventHandler(ignoreCancelled = true)
    public void onChat(AsyncChatEvent e) {
        String text = PlainTextComponentSerializer.plainText().serialize(e.message());
        String clean = censor(text);
        if (!clean.equals(text)) e.message(Component.text(clean));
    }

    @EventHandler(ignoreCancelled = true)
    public void onPrivateMessage(PlayerCommandPreprocessEvent e) {
        String name = e.getMessage().substring(1).split(" ")[0].toLowerCase(Locale.ROOT);
        name = name.substring(name.indexOf(':') + 1);
        if (!Set.of("msg", "tell", "w", "me", "teammsg", "tm", "r", "reply").contains(name)) return;
        // nazwy komendy i nicku odbiorcy nie cenzurujemy
        int skip = Set.of("msg", "tell", "w").contains(name) ? 2 : 1;
        String[] parts = e.getMessage().split(" ", skip + 1);
        if (parts.length > skip) {
            parts[skip] = censor(parts[skip]);
            e.setMessage(String.join(" ", parts));
        }
    }

    private boolean manageWords(CommandSender sender, String[] args) {
        if (args.length == 1 && args[0].equalsIgnoreCase("lista")) {
            sender.sendMessage("§eZablokowane slowa: §f" + (words.isEmpty() ? "brak" : String.join(", ", words)));
            return true;
        }
        if (args.length != 2) return false;
        String word = args[1].toLowerCase(Locale.ROOT);
        if (args[0].equalsIgnoreCase("dodaj") && !normalize(word).isEmpty()) {
            words.add(word);
            sender.sendMessage("§aDodano slowo.");
        } else if (args[0].equalsIgnoreCase("usun")) {
            sender.sendMessage(words.remove(word) ? "§aUsunieto slowo." : "§cNie ma takiego slowa.");
        } else {
            return false;
        }
        getConfig().set("slowa", new ArrayList<>(words));
        saveConfig();
        return true;
    }

    // usuwa triki: wielkie litery, polskie znaki, cyfry zamiast liter, kropki, powtorzenia
    private String normalize(String text) {
        String from = "ąćęłńóśźż013457@$";
        String to = "acelnoszzoieastas";
        StringBuilder out = new StringBuilder();
        for (char c : text.toLowerCase(Locale.ROOT).toCharArray()) {
            int i = from.indexOf(c);
            if (i >= 0) c = to.charAt(i);
            if (Character.isLetter(c) && (out.length() == 0 || out.charAt(out.length() - 1) != c)) out.append(c);
        }
        return out.toString();
    }

    private boolean isBad(String text) {
        String n = normalize(text);
        for (String word : words) {
            String w = normalize(word);
            // krotkie slowa tylko w calosci, zeby nie cenzurowac niewinnych wyrazow
            if (w.length() >= 4 ? n.contains(w) : n.equals(w)) return true;
        }
        return false;
    }

    private String censor(String message) {
        String[] tokens = message.split(" ");
        for (int i = 0; i < tokens.length; ) {
            // laczy litery pisane osobno, np. "s l o w o"
            int end = i;
            StringBuilder joined = new StringBuilder();
            while (end < tokens.length && tokens[end].length() == 1) joined.append(tokens[end++]);
            if (end - i >= 3 && isBad(joined.toString())) {
                while (i < end) tokens[i++] = "*";
                continue;
            }
            if (isBad(tokens[i])) tokens[i] = "*****";
            i++;
        }
        return String.join(" ", tokens);
    }
}
