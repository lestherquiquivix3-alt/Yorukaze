package com.example.yorukaze;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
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
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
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
        double animSeconds = Math.max(0.3, Math.min(3.0, c.getDouble("ability2.animation-seconds", 0.5)));

        final int totalTicks = Math.max(6, (int) Math.round(animSeconds * 20.0));
        final int impactTick = Math.max(2, (int) Math.round(totalTicks * 0.65));

        Location originEye = player.getEyeLocation().clone();
        Vector forward = originEye.getDirection().normalize();
        Vector worldUp = new Vector(0, 1, 0);
        Vector right = forward.clone().crossProduct(worldUp);
        if (right.lengthSquared() < 0.001) right = new Vector(1, 0, 0);
        else right.normalize();
        Vector up = right.clone().crossProduct(forward).normalize();

        List<LivingEntity> targets = new ArrayList<>();
        for (Entity entity : player.getNearbyEntities(range, range, range)) {
            if (!(entity instanceof LivingEntity target) || entity.equals(player)) continue;
            Vector toTarget = target.getLocation().add(0, target.getHeight() * 0.5, 0)
                    .toVector().subtract(originEye.toVector()).normalize();
            if (forward.dot(toTarget) >= 0.20) {
                targets.add(target);
            }
        }

        player.getWorld().playSound(player.getLocation(), Sound.BLOCK_ANVIL_LAND, 0.35f, 2.0f);
        player.getWorld().playSound(player.getLocation(), Sound.ITEM_TRIDENT_THROW, 1.1f, 1.6f);
        player.setVelocity(forward.clone().multiply(0.85).setY(0.15));
        plugin.startAbility2Cooldown(player);

        Particle.DustTransition slashTrail1 = new Particle.DustTransition(Color.WHITE, Color.fromRGB(220, 38, 38), 1.6f);
        Particle.DustTransition slashTrail2 = new Particle.DustTransition(Color.fromRGB(192, 132, 252), Color.fromRGB(153, 27, 27), 1.7f);
        long stayMs = Math.max(220L, (totalTicks * 50L) / 3);
        Title.Times slashTimes = Title.Times.times(Duration.ZERO, Duration.ofMillis(stayMs), Duration.ofMillis(140));

        final Vector finalRight = right;
        final Vector finalUp = up;

        new BukkitRunnable() {
            int tick = 0;
            int stage = 0;

            @Override
            public void run() {
                if (!player.isOnline()) {
                    cancel();
                    return;
                }

                double progress = (double) tick / totalTicks;

                // 1) Cross-screen animated slash HUD on BOTH attacker & hit player(s)
                Component titleText = null;
                Component subText = null;
                if (tick == 0) {
                    titleText = Component.text("\u2726", NamedTextColor.WHITE, TextDecoration.BOLD);
                    subText = Component.text("IAI STANCE", YorukazePlugin.ACCENT_BRIGHT);
                } else if (progress >= 0.15 && stage < 1) {
                    stage = 1;
                    titleText = Component.text("\u2572                    ", NamedTextColor.WHITE, TextDecoration.BOLD);
                    subText = Component.text("  \u2572                  ", YorukazePlugin.CRIMSON);
                } else if (progress >= 0.33 && stage < 2) {
                    stage = 2;
                    titleText = Component.text("    \u2572        \u2571       ", YorukazePlugin.ACCENT_BRIGHT, TextDecoration.BOLD);
                    subText = Component.text("      \u2572    \u2571         ", NamedTextColor.WHITE);
                } else if (progress >= 0.52 && stage < 3) {
                    stage = 3;
                    titleText = Component.text("\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2573\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501", NamedTextColor.WHITE, TextDecoration.BOLD);
                    subText = Component.text("    \u2572   \u2726   \u2571        ", YorukazePlugin.CRIMSON, TextDecoration.BOLD);
                } else if (tick == impactTick && stage < 4) {
                    stage = 4;
                    titleText = Component.text("\u2501\u2501\u2501\u2501\u2501\u2501\u2501 \u2726 \u2501\u2501\u2501\u2501\u2501\u2501\u2501", YorukazePlugin.CRIMSON, TextDecoration.BOLD);
                    subText = Component.text("     \u2571     \u2572         ", TextColor.color(0x991B1B));
                } else if (progress >= 0.82 && stage < 5) {
                    stage = 5;
                    titleText = Component.text("   \u2500  \u2500 \u2726 \u2500  \u2500   ", YorukazePlugin.ACCENT_DARK);
                    subText = Component.empty();
                }

                if (titleText != null) {
                    Title frame = Title.title(titleText, subText, slashTimes);
                    player.showTitle(frame);
                    for (LivingEntity target : targets) {
                        if (target instanceof Player victim && victim.isOnline()) {
                            victim.showTitle(frame);
                        }
                    }
                }

                // 2) Multi-frame 3D diagonal katana slash arc in world + across both viewports
                if (progress >= 0.12 && progress <= 0.80) {
                    double sweep = (progress - 0.12) / 0.68;
                    double sweepStart = -1.35 + (sweep * 2.1);
                    double sweepEnd = sweepStart + 0.65;

                    if (tick == Math.max(1, (int) Math.round(totalTicks * 0.15)) || tick % 3 == 0) {
                        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.25f, 0.7f + (float) (sweep * 0.7));
                    }

                    for (double s = sweepStart; s <= sweepEnd; s += 0.14) {
                        Location p1 = originEye.clone()
                                .add(forward.clone().multiply(2.8))
                                .add(finalRight.clone().multiply(s * 2.3))
                                .add(finalUp.clone().multiply(s * 1.4));
                        player.getWorld().spawnParticle(Particle.DUST_COLOR_TRANSITION, p1, 2, 0.04, 0.04, 0.04, 0, slashTrail1);
                        player.getWorld().spawnParticle(Particle.END_ROD, p1, 1, 0.03, 0.03, 0.03, 0.01);

                        Location p2 = originEye.clone()
                                .add(forward.clone().multiply(2.8))
                                .add(finalRight.clone().multiply(-s * 2.3))
                                .add(finalUp.clone().multiply(s * 1.4));
                        player.getWorld().spawnParticle(Particle.DUST_COLOR_TRANSITION, p2, 2, 0.04, 0.04, 0.04, 0, slashTrail2);
                        player.getWorld().spawnParticle(Particle.CRIT, p2, 1, 0.08, 0.08, 0.08, 0.08);
                    }

                    Location mid = originEye.clone().add(forward.clone().multiply(2.6));
                    player.getWorld().spawnParticle(Particle.SWEEP_ATTACK, mid, 1, 0.6, 0.4, 0.6, 0);
                    player.getWorld().spawnParticle(Particle.CHERRY_LEAVES, mid, 4, 1.1, 0.6, 1.1, 0.05);

                    spawnViewportSlash(player, sweep, slashTrail1);
                    for (LivingEntity target : targets) {
                        if (target instanceof Player victim && victim.isOnline()) {
                            spawnViewportSlash(victim, sweep, slashTrail1);
                        }
                    }
                }

                // 3) Impact & Sheathe Detonation!
                if (tick == impactTick) {
                    internalSkillDamageLock.add(player.getUniqueId());
                    try {
                        for (LivingEntity target : targets) {
                            if (!target.isValid() || target.isDead()) continue;
                            target.damage(damage, player);
                            plugin.applyBleed(target, bleedSec, bleedDmg, player.getUniqueId());
                            target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 8, 2, true, false, false));

                            Location hitCenter = target.getLocation().add(0, target.getHeight() * 0.55, 0);
                            target.getWorld().spawnParticle(Particle.SWEEP_ATTACK, hitCenter, 3, 0.35, 0.35, 0.35, 0);
                            target.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, hitCenter, 22, 0.5, 0.6, 0.5, 0.25);
                            target.getWorld().spawnParticle(Particle.CRIT, hitCenter, 18, 0.45, 0.5, 0.45, 0.25);
                            target.getWorld().spawnParticle(Particle.CHERRY_LEAVES, hitCenter, 16, 0.7, 0.6, 0.7, 0.08);
                            target.getWorld().spawnParticle(Particle.DUST_COLOR_TRANSITION, hitCenter, 20, 0.45, 0.45, 0.45, 0, slashTrail1);
                        }
                    } finally {
                        internalSkillDamageLock.remove(player.getUniqueId());
                    }

                    Location burst = originEye.clone().add(forward.clone().multiply(2.8));
                    player.getWorld().playSound(burst, Sound.ENTITY_PLAYER_ATTACK_CRIT, 1.4f, 0.85f);
                    player.getWorld().playSound(burst, Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 0.9f, 1.5f);
                    player.getWorld().playSound(burst, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.2f, 1.8f);
                }

                if (tick >= totalTicks) {
                    cancel();
                }
                tick++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private void spawnViewportSlash(Player viewer, double progress, Particle.DustTransition trail) {
        Location eye = viewer.getEyeLocation();
        Vector fwd = eye.getDirection().normalize();
        Vector right = fwd.clone().crossProduct(new Vector(0, 1, 0));
        if (right.lengthSquared() < 0.001) right = new Vector(1, 0, 0);
        else right.normalize();
        Vector up = right.clone().crossProduct(fwd).normalize();

        double t = -0.85 + (progress * 1.7);
        for (int i = -2; i <= 2; i++) {
            double k = t + (i * 0.12);
            Location pt1 = eye.clone().add(fwd.clone().multiply(1.35)).add(right.clone().multiply(k)).add(up.clone().multiply(k * 0.65));
            Location pt2 = eye.clone().add(fwd.clone().multiply(1.35)).add(right.clone().multiply(-k)).add(up.clone().multiply(k * 0.65));
            viewer.spawnParticle(Particle.DUST_COLOR_TRANSITION, pt1, 1, 0, 0, 0, 0, trail);
            viewer.spawnParticle(Particle.END_ROD, pt2, 1, 0, 0, 0, 0);
        }
        viewer.spawnParticle(Particle.SWEEP_ATTACK, eye.clone().add(fwd.clone().multiply(1.4)), 1, 0.25, 0.15, 0.25, 0);
    }
}
