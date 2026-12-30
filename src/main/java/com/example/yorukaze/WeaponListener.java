package com.example.yorukaze;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public class WeaponListener implements Listener {

    private final YorukazePlugin plugin;
    private final Set<UUID> internalSkillDamageLock = new HashSet<>();

    public WeaponListener(YorukazePlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        plugin.restoreBossBars(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.removeBossBars(event.getPlayer());
    }

    @EventHandler(ignoreCancelled = true)
    public void onMeleeHit(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player player)) return;
        if (!(event.getEntity() instanceof LivingEntity target)) return;
        if (internalSkillDamageLock.contains(player.getUniqueId())) return;
        if (!plugin.isYorukaze(player.getInventory().getItemInMainHand())) return;

        FileConfiguration c = plugin.getConfig();
        if (!c.getBoolean("passive2.enabled", true)) return;

        int requiredHits = Math.max(1, c.getInt("passive2.hits-required", 10));
        int current = plugin.getHitCounters().getOrDefault(player.getUniqueId(), 0) + 1;

        if (current >= requiredHits) {
            plugin.getHitCounters().put(player.getUniqueId(), 0);
            int bleedSec = Math.max(1, c.getInt("passive2.bleed-seconds", 5));
            double bleedDmg = Math.max(0.5, c.getDouble("passive2.bleed-damage", 1.0));
            plugin.applyBleed(target, bleedSec, bleedDmg, player.getUniqueId());
            player.sendActionBar(Component.text("KETSUEKI NO NOROI! Enemy is bleeding!", YorukazePlugin.CRIMSON));
            target.getWorld().playSound(target.getLocation(), Sound.ENTITY_PLAYER_HURT_SWEET_BERRY_BUSH, 1.0f, 0.8f);
        } else {
            plugin.getHitCounters().put(player.getUniqueId(), current);
        }
    }

    @EventHandler
    public void onKill(EntityDeathEvent event) {
        Player killer = event.getEntity().getKiller();
        if (killer == null) return;
        if (!plugin.isYorukaze(killer.getInventory().getItemInMainHand())) return;

        FileConfiguration c = plugin.getConfig();
        if (!c.getBoolean("passive1.enabled", true)) return;

        int strLevel = Math.max(1, c.getInt("passive1.kill-strength-level", 2));
        int strSeconds = Math.max(1, c.getInt("passive1.kill-strength-seconds", 5));
        killer.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, strSeconds * 20, strLevel - 1, true, false, true));
    }

    @EventHandler
    public void onOffhandPress(PlayerSwapHandItemsEvent event) {
        Player player = event.getPlayer();
        if (!plugin.isYorukaze(event.getOffHandItem())) return;
        event.setCancelled(true);

        if (player.isSneaking()) triggerIaiSlash(player);
        else triggerRaijinsWrath(player);
    }

    private void triggerRaijinsWrath(Player player) {
        FileConfiguration c = plugin.getConfig();
        if (!c.getBoolean("ability1.enabled", true)) return;

        UUID id = player.getUniqueId();
        int remainingCharges = plugin.getDashCharges().getOrDefault(id, 0);
        long windowEnd = plugin.getDashWindowExpiry().getOrDefault(id, 0L);

        if (remainingCharges > 0 && System.currentTimeMillis() < windowEnd) {
            performDash(player, c);
            remainingCharges--;
            plugin.getDashCharges().put(id, remainingCharges);
            if (remainingCharges <= 0) plugin.getDashWindowExpiry().remove(id);
            else player.sendActionBar(Component.text("RAIJIN'S WRATH: " + remainingCharges + " dash left [Press F]", YorukazePlugin.ACCENT_BRIGHT));
            return;
        }

        long cd = plugin.getAbility1RemainingSeconds(player);
        if (cd > 0) {
            player.sendActionBar(Component.text("Raijin's Wrath on cooldown: " + cd + "s", NamedTextColor.RED));
            return;
        }

        int totalDashes = Math.max(1, c.getInt("ability1.dashes", 2));
        int speedLevel = Math.max(1, c.getInt("ability1.speed-level", 3));
        int speedSec = Math.max(1, c.getInt("ability1.speed-seconds", 4));

        player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, speedSec * 20, speedLevel - 1, true, false, true));
        performDash(player, c);

        if (totalDashes > 1) {
            plugin.getDashCharges().put(id, totalDashes - 1);
            plugin.getDashWindowExpiry().put(id, System.currentTimeMillis() + 6000L);
            player.sendActionBar(Component.text("RAIJIN'S WRATH: " + (totalDashes - 1) + " dash left [Press F]", YorukazePlugin.ACCENT_BRIGHT));
        }

        plugin.startAbility1Cooldown(player);
    }

    private void performDash(Player player, FileConfiguration c) {
        double power = c.getDouble("ability1.dash-power", 1.6);
        double dashDamage = c.getDouble("ability1.dash-damage", 0.0);

        Vector dir = player.getLocation().getDirection().normalize().multiply(power);
        dir.setY(Math.max(dir.getY(), 0.28));
        player.setVelocity(dir);

        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.7f, 1.8f);
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.0f, 1.4f);
        player.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, player.getLocation().add(0, 1, 0), 25, 0.4, 0.5, 0.4, 0.15);
        player.getWorld().spawnParticle(Particle.DUST, player.getLocation().add(0, 1, 0),
                18, 0.4, 0.4, 0.4, 0, new Particle.DustOptions(Color.fromRGB(192, 132, 252), 1.3f));

        if (dashDamage > 0) {
            internalSkillDamageLock.add(player.getUniqueId());
            try {
                for (Entity nearby : player.getNearbyEntities(2.6, 2.2, 2.6)) {
                    if (nearby instanceof LivingEntity target && !nearby.equals(player)) {
                        target.damage(dashDamage, player);
                    }
                }
            } finally {
                internalSkillDamageLock.remove(player.getUniqueId());
            }
        }
    }

    private void triggerIaiSlash(Player player) {
        FileConfiguration c = plugin.getConfig();
        if (!c.getBoolean("ability2.enabled", true)) return;

        long cd = plugin.getAbility2RemainingSeconds(player);
        if (cd > 0) {
            player.sendActionBar(Component.text("Iai Slash on cooldown: " + cd + "s", NamedTextColor.RED));
            return;
        }

        double damage = Math.max(0.5, c.getDouble("ability2.damage", 8.0));
        int bleedSec = Math.max(1, c.getInt("ability2.bleed-seconds", 5));
        double bleedDmg = Math.max(0.5, c.getDouble("ability2.bleed-damage", 1.0));
        double range = Math.max(2.0, c.getDouble("ability2.range", 5.5));

        Location eye = player.getEyeLocation();
        Vector forward = eye.getDirection().normalize();

        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.4f, 0.75f);
        player.getWorld().playSound(player.getLocation(), Sound.ITEM_TRIDENT_THROW, 1.0f, 1.3f);

        Vector right = new Vector(-forward.getZ(), 0, forward.getX()).normalize();
        if (right.lengthSquared() < 0.01) right = new Vector(1, 0, 0);
        for (int i = -6; i <= 6; i++) {
            double angle = i * 0.14;
            Location point = eye.clone()
                    .add(forward.clone().multiply(2.4))
                    .add(right.clone().multiply(Math.sin(angle) * 2.2))
                    .add(0, -0.3 + (i * 0.05), 0);
            player.getWorld().spawnParticle(Particle.DUST, point, 3, 0.05, 0.05, 0.05, 0,
                    new Particle.DustOptions(Color.fromRGB(220, 38, 38), 1.4f));
            if (i % 3 == 0) player.getWorld().spawnParticle(Particle.SWEEP_ATTACK, point, 1, 0, 0, 0, 0);
        }

        internalSkillDamageLock.add(player.getUniqueId());
        try {
            for (Entity entity : player.getNearbyEntities(range, range, range)) {
                if (!(entity instanceof LivingEntity target) || entity.equals(player)) continue;
                Vector toTarget = target.getLocation().add(0, target.getHeight() * 0.5, 0)
                        .toVector().subtract(eye.toVector()).normalize();
                if (forward.dot(toTarget) < 0.25) continue;

                target.damage(damage, player);
                plugin.applyBleed(target, bleedSec, bleedDmg, player.getUniqueId());
            }
        } finally {
            internalSkillDamageLock.remove(player.getUniqueId());
        }

        plugin.startAbility2Cooldown(player);
    }
}
