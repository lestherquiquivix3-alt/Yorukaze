package com.example.yorukaze;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

public class YorukazeCommand implements CommandExecutor, TabCompleter {

    private final YorukazePlugin plugin;

    public YorukazeCommand(YorukazePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }
        switch (args[0].toLowerCase()) {
            case "give" -> {
                Player target;
                boolean force = false;
                if (args.length >= 2) {
                    target = Bukkit.getPlayerExact(args[1]);
                    if (target == null) {
                        sender.sendMessage(Component.text("Player not found: " + args[1], NamedTextColor.RED));
                        return true;
                    }
                    if (args.length >= 3 && args[2].equalsIgnoreCase("force")) force = true;
                } else {
                    if (!(sender instanceof Player p)) {
                        sender.sendMessage(Component.text("Usage: /yorukaze give <player> [force]", NamedTextColor.RED));
                        return true;
                    }
                    target = p;
                }
                boolean enforce = plugin.getConfig().getBoolean("weapon.enforce-one-of-one", true);
                boolean claimed = plugin.getConfig().getBoolean("weapon.claimed", false);
                if (enforce && claimed && !force) {
                    sender.sendMessage(Component.text("Yorukaze is a 1/1 weapon and has already been claimed! Use '/yorukaze give " + target.getName() + " force' or reset it in /yorukaze config.", NamedTextColor.RED));
                    return true;
                }
                plugin.getConfig().set("weapon.claimed", true);
                plugin.saveConfig();
                target.getInventory().addItem(plugin.createYorukaze());
                target.sendMessage(Component.text("You have been bestowed the 1/1 katana: Yorukaze!", YorukazePlugin.ACCENT_BRIGHT));
                if (!target.equals(sender)) {
                    sender.sendMessage(Component.text("Gave Yorukaze to " + target.getName() + ".", NamedTextColor.GREEN));
                }
                return true;
            }
            case "config", "gui", "menu" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage(Component.text("Only players can open the Config GUI.", NamedTextColor.RED));
                    return true;
                }
                new ConfigGui(plugin).open(player);
                return true;
            }
            case "reload" -> {
                plugin.reloadConfig();
                plugin.syncAllOnlineYorukaze();
                sender.sendMessage(Component.text("Yorukaze config reloaded & synced! (Made by Les13)", NamedTextColor.GREEN));
                return true;
            }
            default -> {
                sendHelp(sender);
                return true;
            }
        }
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage(Component.text("--- Yorukaze (Made by Les13) ---", YorukazePlugin.ACCENT_BRIGHT));
        sender.sendMessage(Component.text("/yorukaze give [player] [force]", NamedTextColor.GRAY));
        sender.sendMessage(Component.text("/yorukaze config", NamedTextColor.GRAY));
        sender.sendMessage(Component.text("/yorukaze reload", NamedTextColor.GRAY));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) return List.of("give", "config", "reload");
        if (args.length == 2 && args[0].equalsIgnoreCase("give")) {
            List<String> names = new ArrayList<>();
            for (Player p : Bukkit.getOnlinePlayers()) names.add(p.getName());
            return names;
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("give")) return List.of("force");
        return List.of();
    }
}
