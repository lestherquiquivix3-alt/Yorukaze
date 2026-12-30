package com.example.yorukaze;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;

public class ConfigGui implements Listener {

    private final YorukazePlugin plugin;

    public static class MenuHolder implements InventoryHolder {
        @Override
        public Inventory getInventory() { return null; }
    }

    public ConfigGui(YorukazePlugin plugin) {
        this.plugin = plugin;
    }

    public void open(Player player) {
        Inventory inv = Bukkit.createInventory(new MenuHolder(), 45,
                Component.text("Yorukaze Config", YorukazePlugin.ACCENT_BRIGHT, TextDecoration.BOLD));
        populate(inv);
        player.openInventory(inv);
    }

    private void populate(Inventory inv) {
        inv.clear();
        FileConfiguration c = plugin.getConfig();

        inv.setItem(0, toggleItem(Material.ENDER_EYE, "Passive 1: Yoru no Kage", c.getBoolean("passive1.enabled", true)));
        inv.setItem(1, intItem(Material.SUGAR, "P1 Speed Level", c.getInt("passive1.speed-level", 2), "L:+1 | R:-1"));
        inv.setItem(2, intItem(Material.COBWEB, "P1 Weaving Level", c.getInt("passive1.weaving-level", 2), "L:+1 | R:-1"));
        inv.setItem(3, toggleItem(Material.POTION, "P1 Night Invisibility", c.getBoolean("passive1.night-invisibility", true)));
        inv.setItem(4, intItem(Material.BLAZE_POWDER, "P1 Kill Strength Level", c.getInt("passive1.kill-strength-level", 2), "L:+1 | R:-1"));
        inv.setItem(5, intItem(Material.CLOCK, "P1 Strength Duration (s)", c.getInt("passive1.kill-strength-seconds", 5), "L:+1 | R:-1"));

        inv.setItem(9, toggleItem(Material.REDSTONE, "Passive 2: Blood Curse", c.getBoolean("passive2.enabled", true)));
        inv.setItem(10, intItem(Material.IRON_SWORD, "P2 Hits Required", c.getInt("passive2.hits-required", 10), "L:+1 | R:-1"));
        inv.setItem(11, intItem(Material.CLOCK, "P2 Bleed Duration (s)", c.getInt("passive2.bleed-seconds", 5), "L:+1 | R:-1"));
        inv.setItem(12, doubleItem(Material.RED_DYE, "P2 Bleed Damage (HP/s)", c.getDouble("passive2.bleed-damage", 1.0),
                plugin.formatHearts(c.getDouble("passive2.bleed-damage", 1.0)) + "/s", "L:+0.5 | R:-0.5"));

        inv.setItem(18, toggleItem(Material.LIGHTNING_ROD, "Ability 1: Raijin's Wrath", c.getBoolean("ability1.enabled", true)));
        inv.setItem(19, intItem(Material.CLOCK, "A1 Cooldown (s)", c.getInt("ability1.cooldown-seconds", 60), "L:+5 | R:-5 | Shift:+/-1"));
        inv.setItem(20, intItem(Material.FEATHER, "A1 Dash Count", c.getInt("ability1.dashes", 2), "L:+1 | R:-1"));
        inv.setItem(21, doubleItem(Material.WIND_CHARGE, "A1 Dash Power", c.getDouble("ability1.dash-power", 1.6), "", "L:+0.2 | R:-0.2"));
        inv.setItem(22, doubleItem(Material.GOLDEN_SWORD, "A1 Dash Damage (HP)", c.getDouble("ability1.dash-damage", 0.0),
                plugin.formatHearts(c.getDouble("ability1.dash-damage", 0.0)), "L:+1.0 | R:-1.0"));
        inv.setItem(23, intItem(Material.SUGAR, "A1 Speed Level", c.getInt("ability1.speed-level", 3), "L:+1 | R:-1"));
        inv.setItem(24, intItem(Material.CLOCK, "A1 Speed Duration (s)", c.getInt("ability1.speed-seconds", 4), "L:+1 | R:-1"));

        inv.setItem(27, toggleItem(Material.NETHERITE_SWORD, "Ability 2: Iai Slash", c.getBoolean("ability2.enabled", true)));
        inv.setItem(28, intItem(Material.CLOCK, "A2 Cooldown (s)", c.getInt("ability2.cooldown-seconds", 90), "L:+5 | R:-5 | Shift:+/-1"));
        inv.setItem(29, doubleItem(Material.DIAMOND_SWORD, "A2 Slash Damage (HP)", c.getDouble("ability2.damage", 8.0),
                plugin.formatHearts(c.getDouble("ability2.damage", 8.0)), "L:+1.0 | R:-1.0 | Shift:+/-0.5"));
        inv.setItem(30, intItem(Material.CLOCK, "A2 Bleed Duration (s)", c.getInt("ability2.bleed-seconds", 5), "L:+1 | R:-1"));
        inv.setItem(31, doubleItem(Material.RED_DYE, "A2 Bleed Damage (HP/s)", c.getDouble("ability2.bleed-damage", 1.0),
                plugin.formatHearts(c.getDouble("ability2.bleed-damage", 1.0)) + "/s", "L:+0.5 | R:-0.5"));
        inv.setItem(32, doubleItem(Material.SPYGLASS, "A2 Slash Range (Blocks)", c.getDouble("ability2.range", 5.5), "", "L:+0.5 | R:-0.5"));

        inv.setItem(36, doubleItem(Material.NETHERITE_AXE, "Weapon Attack Damage", c.getDouble("weapon.attack-damage", 8.0), "", "L:+1.0 | R:-1.0 | Shift:+/-0.5"));
        inv.setItem(37, doubleItem(Material.FEATHER, "Weapon Attack Speed", c.getDouble("weapon.attack-speed", 1.6), "", "L:+0.1 | R:-0.1"));
        inv.setItem(38, toggleItem(Material.NETHER_STAR, "Enforce 1/1 Limit", c.getBoolean("weapon.enforce-one-of-one", true)));
        inv.setItem(39, actionItem(Material.NAME_TAG, "Reset 1/1 Claimed Flag", List.of(
                Component.text("Claimed: " + c.getBoolean("weapon.claimed", false), NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false),
                Component.text("Click to allow /yorukaze give again", NamedTextColor.YELLOW).decoration(TextDecoration.ITALIC, false))));
        inv.setItem(42, actionItem(Material.LIME_CONCRETE, "Save & Sync Online Blades", List.of(
                Component.text("Saves config & updates held Yorukaze", NamedTextColor.GREEN).decoration(TextDecoration.ITALIC, false))));
        inv.setItem(44, actionItem(Material.AMETHYST_SHARD, "Yorukaze Plugin", List.of(
                Component.text("Made by Les13", YorukazePlugin.ACCENT_BRIGHT).decoration(TextDecoration.ITALIC, false))));
    }

    @EventHandler
    public void onMenuClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof MenuHolder)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (event.getClickedInventory() == null || !(event.getClickedInventory().getHolder() instanceof MenuHolder)) return;

        ClickType click = event.getClick();
        if (!click.isLeftClick() && !click.isRightClick()) return;
        int dir = click.isLeftClick() ? 1 : -1;
        boolean shift = click.isShiftClick();
        FileConfiguration c = plugin.getConfig();

        switch (event.getSlot()) {
            case 0 -> toggle(c, "passive1.enabled");
            case 1 -> adjustInt(c, "passive1.speed-level", dir, 1, 5);
            case 2 -> adjustInt(c, "passive1.weaving-level", dir, 1, 5);
            case 3 -> toggle(c, "passive1.night-invisibility");
            case 4 -> adjustInt(c, "passive1.kill-strength-level", dir, 1, 5);
            case 5 -> adjustInt(c, "passive1.kill-strength-seconds", dir, 1, 60);
            case 9 -> toggle(c, "passive2.enabled");
            case 10 -> adjustInt(c, "passive2.hits-required", dir, 1, 50);
            case 11 -> adjustInt(c, "passive2.bleed-seconds", dir, 1, 30);
            case 12 -> adjustDouble(c, "passive2.bleed-damage", dir * 0.5, 0.5, 20.0);
            case 18 -> toggle(c, "ability1.enabled");
            case 19 -> adjustInt(c, "ability1.cooldown-seconds", dir * (shift ? 1 : 5), 1, 600);
            case 20 -> adjustInt(c, "ability1.dashes", dir, 1, 5);
            case 21 -> adjustDouble(c, "ability1.dash-power", dir * 0.2, 0.4, 4.0);
            case 22 -> adjustDouble(c, "ability1.dash-damage", dir * 1.0, 0.0, 40.0);
            case 23 -> adjustInt(c, "ability1.speed-level", dir, 1, 5);
            case 24 -> adjustInt(c, "ability1.speed-seconds", dir, 1, 30);
            case 27 -> toggle(c, "ability2.enabled");
            case 28 -> adjustInt(c, "ability2.cooldown-seconds", dir * (shift ? 1 : 5), 1, 600);
            case 29 -> adjustDouble(c, "ability2.damage", dir * (shift ? 0.5 : 1.0), 1.0, 50.0);
            case 30 -> adjustInt(c, "ability2.bleed-seconds", dir, 1, 30);
            case 31 -> adjustDouble(c, "ability2.bleed-damage", dir * 0.5, 0.5, 20.0);
            case 32 -> adjustDouble(c, "ability2.range", dir * 0.5, 2.0, 15.0);
            case 36 -> adjustDouble(c, "weapon.attack-damage", dir * (shift ? 0.5 : 1.0), 1.0, 50.0);
            case 37 -> adjustDouble(c, "weapon.attack-speed", dir * 0.1, 0.4, 4.0);
            case 38 -> toggle(c, "weapon.enforce-one-of-one");
            case 39 -> {
                c.set("weapon.claimed", false);
                player.sendMessage(Component.text("1/1 claim flag reset!", NamedTextColor.GREEN));
            }
            case 42 -> player.sendMessage(Component.text("Yorukaze config saved & synced!", NamedTextColor.GREEN));
            default -> { return; }
        }

        plugin.saveConfig();
        plugin.syncAllOnlineYorukaze();
        populate(event.getInventory());
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 1.2f);
    }

    private void toggle(FileConfiguration c, String path) { c.set(path, !c.getBoolean(path, true)); }
    private void adjustInt(FileConfiguration c, String path, int delta, int min, int max) {
        c.set(path, Math.max(min, Math.min(max, c.getInt(path, min) + delta)));
    }
    private void adjustDouble(FileConfiguration c, String path, double delta, double min, double max) {
        c.set(path, Math.max(min, Math.min(max, Math.round((c.getDouble(path, min) + delta) * 100.0) / 100.0)));
    }

    private ItemStack toggleItem(Material mat, String name, boolean enabled) {
        return actionItem(mat, name, List.of(
                Component.text("Status: ", NamedTextColor.GRAY)
                        .append(Component.text(enabled ? "ENABLED" : "DISABLED", enabled ? NamedTextColor.GREEN : NamedTextColor.RED))
                        .decoration(TextDecoration.ITALIC, false),
                Component.text("Click to toggle", NamedTextColor.YELLOW).decoration(TextDecoration.ITALIC, false)));
    }

    private ItemStack intItem(Material mat, String name, int value, String controls) {
        return actionItem(mat, name, List.of(
                Component.text("Value: " + value, NamedTextColor.WHITE).decoration(TextDecoration.ITALIC, false),
                Component.text(controls, NamedTextColor.YELLOW).decoration(TextDecoration.ITALIC, false)));
    }

    private ItemStack doubleItem(Material mat, String name, double value, String extra, String controls) {
        String text = String.format("%.2f", value).replaceAll("\\.?0+$", "");
        if (!extra.isEmpty()) text += " (" + extra + ")";
        return actionItem(mat, name, List.of(
                Component.text("Value: " + text, NamedTextColor.WHITE).decoration(TextDecoration.ITALIC, false),
                Component.text(controls, NamedTextColor.YELLOW).decoration(TextDecoration.ITALIC, false)));
    }

    private ItemStack actionItem(Material mat, String name, List<Component> lore) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.text(name, YorukazePlugin.ACCENT_BRIGHT).decoration(TextDecoration.ITALIC, false));
            meta.lore(lore);
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ADDITIONAL_TOOLTIP);
            item.setItemMeta(meta);
        }
        return item;
    }
}
