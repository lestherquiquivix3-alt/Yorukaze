package com.example.yorukaze;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class YorukazePlugin extends JavaPlugin {

    public static final TextColor ACCENT_BRIGHT = TextColor.color(0xC084FC);
    public static final TextColor ACCENT_DARK = TextColor.color(0x9333EA);
    public static final TextColor CRIMSON = TextColor.color(0xEF4444);
    public static final TextColor LORE_GRAY = TextColor.color(0x888888);
    public static final TextColor DESC_GRAY = TextColor.color(0xCCCCCC);
    public static final TextColor PIPE_GRAY = TextColor.color(0x555555);

    private NamespacedKey weaponKey;
    private NamespacedKey damageAttrKey;
    private NamespacedKey speedAttrKey;
    private NamespacedKey katanaModelKey;

    private final Map<UUID, Long> ability1Cooldowns = new HashMap<>();
    private final Map<UUID, Long> ability2Cooldowns = new HashMap<>();
    private final Map<UUID, BossBar> ability1Bars = new HashMap<>();
    private final Map<UUID, BossBar> ability2Bars = new HashMap<>();
    private final Map<UUID, Long> dashWindowExpiry = new HashMap<>();
    private final Map<UUID, Integer> dashCharges = new HashMap<>();
    private final Map<UUID, Integer> hitCounters = new HashMap<>();
    private final Map<UUID, BleedState> activeBleeds = new HashMap<>();

    public static class BleedState {
        public int remainingSeconds;
        public double damagePerSecond;
        public UUID attackerId;

        public BleedState(int remainingSeconds, double damagePerSecond, UUID attackerId) {
            this.remainingSeconds = remainingSeconds;
            this.damagePerSecond = damagePerSecond;
            this.attackerId = attackerId;
        }
    }

    @Override
    public void onEnable() {
        weaponKey = new NamespacedKey(this, "yorukaze_weapon");
        damageAttrKey = new NamespacedKey(this, "yorukaze_damage");
        speedAttrKey = new NamespacedKey(this, "yorukaze_speed");
        katanaModelKey = new NamespacedKey("yorukaze", "katana");

        setupDefaults();

        YorukazeCommand command = new YorukazeCommand(this);
        if (getCommand("yorukaze") != null) {
            getCommand("yorukaze").setExecutor(command);
            getCommand("yorukaze").setTabCompleter(command);
        }

        getServer().getPluginManager().registerEvents(new WeaponListener(this), this);
        getServer().getPluginManager().registerEvents(new ConfigGui(this), this);

        startPassiveAndBossBarTask();
        startBleedTask();

        getLogger().info("Yorukaze plugin enabled! Made by Les13");
    }

    @Override
    public void onDisable() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            removeBossBars(player);
        }
    }

    private void setupDefaults() {
        FileConfiguration c = getConfig();
        c.addDefault("weapon.attack-damage", 8.0);
        c.addDefault("weapon.attack-speed", 1.6);
        c.addDefault("weapon.enforce-one-of-one", true);
        c.addDefault("weapon.claimed", false);

        c.addDefault("passive1.enabled", true);
        c.addDefault("passive1.speed-level", 2);
        c.addDefault("passive1.weaving-level", 2);
        c.addDefault("passive1.night-invisibility", true);
        c.addDefault("passive1.kill-strength-level", 2);
        c.addDefault("passive1.kill-strength-seconds", 5);

        c.addDefault("passive2.enabled", true);
        c.addDefault("passive2.hits-required", 10);
        c.addDefault("passive2.bleed-seconds", 5);
        c.addDefault("passive2.bleed-damage", 1.0);

        c.addDefault("ability1.enabled", true);
        c.addDefault("ability1.cooldown-seconds", 60);
        c.addDefault("ability1.dashes", 2);
        c.addDefault("ability1.dash-power", 1.6);
        c.addDefault("ability1.dash-damage", 0.0);
        c.addDefault("ability1.speed-level", 3);
        c.addDefault("ability1.speed-seconds", 4);

        c.addDefault("ability2.enabled", true);
        c.addDefault("ability2.cooldown-seconds", 90);
        c.addDefault("ability2.damage", 8.0);
        c.addDefault("ability2.bleed-seconds", 5);
        c.addDefault("ability2.bleed-damage", 1.0);
        c.addDefault("ability2.range", 5.5);

        c.options().copyDefaults(true);
        saveConfig();
    }

    public ItemStack createYorukaze() {
        ItemStack item = new ItemStack(Material.NETHERITE_SWORD);
        applyYorukazeMeta(item);
        return item;
    }

    public void applyYorukazeMeta(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return;

        FileConfiguration c = getConfig();
        double atkDmg = c.getDouble("weapon.attack-damage", 8.0);
        double atkSpd = c.getDouble("weapon.attack-speed", 1.6);

        meta.displayName(Component.text("Yorukaze", ACCENT_BRIGHT).decoration(TextDecoration.ITALIC, false));
        meta.setItemModel(katanaModelKey);
        meta.setUnbreakable(true);
        meta.addItemFlags(ItemFlag.HIDE_UNBREAKABLE);

        meta.removeAttributeModifier(Attribute.ATTACK_DAMAGE);
        meta.removeAttributeModifier(Attribute.ATTACK_SPEED);
        meta.addAttributeModifier(Attribute.ATTACK_DAMAGE, new AttributeModifier(
                damageAttrKey, atkDmg - 1.0, AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND));
        meta.addAttributeModifier(Attribute.ATTACK_SPEED, new AttributeModifier(
                speedAttrKey, atkSpd - 4.0, AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND));

        List<Component> lore = new ArrayList<>();
        lore.add(plain("A cursed katana forged from midnight wind and thunder.", LORE_GRAY));
        lore.add(plain("Only one blade exists in the realm.", LORE_GRAY));
        lore.add(Component.empty());
        lore.add(plain("Rarity: 1/1", CRIMSON));

        lore.add(Component.empty());
        lore.add(header("YORU NO KAGE", "PASSIVE"));
        if (c.getBoolean("passive1.enabled", true)) {
            int spd = c.getInt("passive1.speed-level", 2);
            int weav = c.getInt("passive1.weaving-level", 2);
            int str = c.getInt("passive1.kill-strength-level", 2);
            int strSec = c.getInt("passive1.kill-strength-seconds", 5);
            lore.add(Component.empty()
                    .append(plain("Gain permanent ", DESC_GRAY))
                    .append(plain("Speed " + toRoman(spd), NamedTextColor.WHITE))
                    .append(plain(" and ", DESC_GRAY))
                    .append(plain("Weaving " + toRoman(weav), NamedTextColor.WHITE))
                    .append(plain(".", DESC_GRAY)));
            if (c.getBoolean("passive1.night-invisibility", true)) {
                lore.add(Component.empty()
                        .append(plain("Gain ", DESC_GRAY))
                        .append(plain("Invisibility", NamedTextColor.WHITE))
                        .append(plain(" during nighttime.", DESC_GRAY)));
            }
            lore.add(Component.empty()
                    .append(plain("After every kill, gain ", DESC_GRAY))
                    .append(plain("Strength " + toRoman(str), NamedTextColor.WHITE))
                    .append(plain(" for ", DESC_GRAY))
                    .append(plain(strSec + "s", NamedTextColor.WHITE))
                    .append(plain(".", DESC_GRAY)));
        } else {
            lore.add(plain("Disabled in config.", PIPE_GRAY));
        }

        lore.add(Component.empty());
        lore.add(header("KETSUEKI NO NOROI", "PASSIVE"));
        if (c.getBoolean("passive2.enabled", true)) {
            int hits = c.getInt("passive2.hits-required", 10);
            int bleedSec = c.getInt("passive2.bleed-seconds", 5);
            double bleedDmg = c.getDouble("passive2.bleed-damage", 1.0);
            lore.add(Component.empty()
                    .append(plain("Every ", DESC_GRAY))
                    .append(plain(hits + " hits", NamedTextColor.WHITE))
                    .append(plain(" inflicts ", DESC_GRAY))
                    .append(plain("Bleeding", NamedTextColor.WHITE))
                    .append(plain(" (" + bleedSec + "s, " + formatHearts(bleedDmg) + "/s).", DESC_GRAY)));
        } else {
            lore.add(plain("Disabled in config.", PIPE_GRAY));
        }

        lore.add(Component.empty());
        lore.add(header("RAIJIN'S WRATH", "ABILITY 1"));
        lore.add(cooldownTriggerLine(c.getInt("ability1.cooldown-seconds", 60), "OFFHAND"));
        if (c.getBoolean("ability1.enabled", true)) {
            int dashes = c.getInt("ability1.dashes", 2);
            int spd = c.getInt("ability1.speed-level", 3);
            int spdSec = c.getInt("ability1.speed-seconds", 4);
            double dashDmg = c.getDouble("ability1.dash-damage", 0.0);
            lore.add(Component.empty()
                    .append(plain("Gain ", DESC_GRAY))
                    .append(plain(dashes + " consecutive dashes", NamedTextColor.WHITE))
                    .append(plain(" forward", DESC_GRAY)));
            Component line2 = Component.empty()
                    .append(plain("and ", DESC_GRAY))
                    .append(plain("Speed " + toRoman(spd), NamedTextColor.WHITE))
                    .append(plain(" for ", DESC_GRAY))
                    .append(plain(spdSec + "s", NamedTextColor.WHITE))
                    .append(plain(".", DESC_GRAY));
            if (dashDmg > 0) {
                line2 = line2.append(plain(" (" + formatHearts(dashDmg) + " dash dmg)", DESC_GRAY));
            }
            lore.add(line2);
        } else {
            lore.add(plain("Disabled in config.", PIPE_GRAY));
        }

        lore.add(Component.empty());
        lore.add(header("IAI SLASH", "ABILITY 2"));
        lore.add(cooldownTriggerLine(c.getInt("ability2.cooldown-seconds", 90), "OFFHAND + CROUCH"));
        if (c.getBoolean("ability2.enabled", true)) {
            double dmg = c.getDouble("ability2.damage", 8.0);
            int bleedSec = c.getInt("ability2.bleed-seconds", 5);
            lore.add(plain("Perform a swift samurai sword slash,", DESC_GRAY));
            lore.add(Component.empty()
                    .append(plain("dealing ", DESC_GRAY))
                    .append(plain(formatHearts(dmg), NamedTextColor.WHITE))
                    .append(plain(" and ", DESC_GRAY))
                    .append(plain("Bleeding", NamedTextColor.WHITE))
                    .append(plain(" for ", DESC_GRAY))
                    .append(plain(bleedSec + "s", NamedTextColor.WHITE))
                    .append(plain(".", DESC_GRAY)));
        } else {
            lore.add(plain("Disabled in config.", PIPE_GRAY));
        }

        meta.lore(lore);
        meta.getPersistentDataContainer().set(weaponKey, PersistentDataType.BYTE, (byte) 1);
        item.setItemMeta(meta);
    }

    public void syncAllOnlineYorukaze() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            for (ItemStack item : player.getInventory().getContents()) {
                if (isYorukaze(item)) applyYorukazeMeta(item);
            }
        }
    }

    public boolean isYorukaze(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        return item.getItemMeta().getPersistentDataContainer().has(weaponKey, PersistentDataType.BYTE);
    }

    private Component plain(String text, TextColor color) {
        return Component.text(text, color).decoration(TextDecoration.ITALIC, false);
    }

    private Component header(String title, String tag) {
        return Component.empty()
                .append(Component.text(title, ACCENT_BRIGHT, TextDecoration.BOLD).decoration(TextDecoration.ITALIC, false))
                .append(Component.text(" | ", PIPE_GRAY).decoration(TextDecoration.ITALIC, false))
                .append(Component.text(tag, ACCENT_DARK).decoration(TextDecoration.ITALIC, false));
    }

    private Component cooldownTriggerLine(int seconds, String trigger) {
        return Component.empty()
                .append(plain("\u23F1 " + seconds + "s ", NamedTextColor.GRAY))
                .append(plain("\u25B8 " + trigger, CRIMSON));
    }

    public String formatHearts(double hp) {
        double hearts = hp / 2.0;
        if (Math.abs(hearts - Math.round(hearts)) < 0.01) {
            long h = Math.round(hearts);
            return h + (h == 1 ? " heart" : " hearts");
        }
        return String.format("%.1f hearts", hearts);
    }

    public String toRoman(int level) {
        return switch (Math.max(1, level)) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            case 4 -> "IV";
            case 5 -> "V";
            default -> String.valueOf(level);
        };
    }

    public void applyBleed(LivingEntity target, int seconds, double dmgPerSec, UUID attackerId) {
        activeBleeds.put(target.getUniqueId(), new BleedState(seconds, dmgPerSec, attackerId));
    }

    public void startAbility1Cooldown(Player player) {
        int seconds = Math.max(1, getConfig().getInt("ability1.cooldown-seconds", 60));
        ability1Cooldowns.put(player.getUniqueId(), System.currentTimeMillis() + (seconds * 1000L));
        updateBossBar(player, ability1Cooldowns, ability1Bars, "RAIJIN'S WRATH", seconds, BossBar.Color.PURPLE);
    }

    public void startAbility2Cooldown(Player player) {
        int seconds = Math.max(1, getConfig().getInt("ability2.cooldown-seconds", 90));
        ability2Cooldowns.put(player.getUniqueId(), System.currentTimeMillis() + (seconds * 1000L));
        updateBossBar(player, ability2Cooldowns, ability2Bars, "IAI SLASH", seconds, BossBar.Color.RED);
    }

    public long getAbility1RemainingSeconds(Player player) {
        long end = ability1Cooldowns.getOrDefault(player.getUniqueId(), 0L);
        long diff = end - System.currentTimeMillis();
        return diff > 0 ? (diff / 1000L) + 1 : 0;
    }

    public long getAbility2RemainingSeconds(Player player) {
        long end = ability2Cooldowns.getOrDefault(player.getUniqueId(), 0L);
        long diff = end - System.currentTimeMillis();
        return diff > 0 ? (diff / 1000L) + 1 : 0;
    }

    public void restoreBossBars(Player player) {
        int total1 = Math.max(1, getConfig().getInt("ability1.cooldown-seconds", 60));
        int total2 = Math.max(1, getConfig().getInt("ability2.cooldown-seconds", 90));
        updateBossBar(player, ability1Cooldowns, ability1Bars, "RAIJIN'S WRATH", total1, BossBar.Color.PURPLE);
        updateBossBar(player, ability2Cooldowns, ability2Bars, "IAI SLASH", total2, BossBar.Color.RED);
    }

    public void removeBossBars(Player player) {
        BossBar b1 = ability1Bars.remove(player.getUniqueId());
        if (b1 != null) player.hideBossBar(b1);
        BossBar b2 = ability2Bars.remove(player.getUniqueId());
        if (b2 != null) player.hideBossBar(b2);
    }

    private void updateBossBar(Player player, Map<UUID, Long> map, Map<UUID, BossBar> bars,
                               String abilityName, int totalSeconds, BossBar.Color color) {
        UUID id = player.getUniqueId();
        long end = map.getOrDefault(id, 0L);
        long remainingMs = end - System.currentTimeMillis();
        if (remainingMs <= 0) {
            map.remove(id);
            BossBar existing = bars.remove(id);
            if (existing != null) player.hideBossBar(existing);
            return;
        }
        long sec = (remainingMs / 1000L) + 1;
        float progress = Math.max(0.0f, Math.min(1.0f, (float) remainingMs / (totalSeconds * 1000.0f)));
        Component title = Component.empty()
                .append(Component.text(abilityName, ACCENT_BRIGHT, TextDecoration.BOLD))
                .append(Component.text(" | ", PIPE_GRAY))
                .append(Component.text("\u23F1 " + sec + "s", NamedTextColor.GRAY));
        BossBar bar = bars.get(id);
        if (bar == null) {
            bar = BossBar.bossBar(title, progress, color, BossBar.Overlay.PROGRESS);
            bars.put(id, bar);
            player.showBossBar(bar);
        } else {
            bar.name(title);
            bar.progress(progress);
        }
    }

    private void startPassiveAndBossBarTask() {
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            FileConfiguration c = getConfig();
            boolean p1Enabled = c.getBoolean("passive1.enabled", true);
            int speedAmp = Math.max(0, c.getInt("passive1.speed-level", 2) - 1);
            int weavingAmp = Math.max(0, c.getInt("passive1.weaving-level", 2) - 1);
            boolean nightInvis = c.getBoolean("passive1.night-invisibility", true);
            int total1 = Math.max(1, c.getInt("ability1.cooldown-seconds", 60));
            int total2 = Math.max(1, c.getInt("ability2.cooldown-seconds", 90));

            for (Player player : Bukkit.getOnlinePlayers()) {
                updateBossBar(player, ability1Cooldowns, ability1Bars, "RAIJIN'S WRATH", total1, BossBar.Color.PURPLE);
                updateBossBar(player, ability2Cooldowns, ability2Bars, "IAI SLASH", total2, BossBar.Color.RED);

                if (!p1Enabled) continue;
                if (!isYorukaze(player.getInventory().getItemInMainHand())) continue;

                player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 35, speedAmp, true, false, true));
                player.addPotionEffect(new PotionEffect(PotionEffectType.WEAVING, 35, weavingAmp, true, false, true));
                if (nightInvis) {
                    long time = player.getWorld().getTime();
                    if (time >= 13000 && time < 23500) {
                        player.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, 35, 0, true, false, true));
                    }
                }
            }
        }, 10L, 10L);
    }

    private void startBleedTask() {
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            Iterator<Map.Entry<UUID, BleedState>> it = activeBleeds.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<UUID, BleedState> entry = it.next();
                var entity = Bukkit.getEntity(entry.getKey());
                BleedState state = entry.getValue();
                if (!(entity instanceof LivingEntity target) || !target.isValid() || target.isDead() || state.remainingSeconds <= 0) {
                    it.remove();
                    continue;
                }
                Player attacker = state.attackerId != null ? Bukkit.getPlayer(state.attackerId) : null;
                if (attacker != null) target.damage(state.damagePerSecond, attacker);
                else target.damage(state.damagePerSecond);

                target.getWorld().spawnParticle(Particle.DUST,
                        target.getLocation().add(0, target.getHeight() * 0.55, 0),
                        10, 0.25, 0.3, 0.25, 0,
                        new Particle.DustOptions(Color.fromRGB(190, 15, 35), 1.2f));
                state.remainingSeconds--;
                if (state.remainingSeconds <= 0) it.remove();
            }
        }, 20L, 20L);
    }

    public Map<UUID, Long> getDashWindowExpiry() { return dashWindowExpiry; }
    public Map<UUID, Integer> getDashCharges() { return dashCharges; }
    public Map<UUID, Integer> getHitCounters() { return hitCounters; }
}
