package com.example.yorukaze;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.damage.DamageType;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class WeaponListener implements Listener {

    private final YorukazePlugin plugin;
    private final Set<UUID> internalSkillDamageLock = new HashSet<>();
    private final Map<UUID, Long> lastSweepFxMs = new HashMap<>();

    public WeaponListener(YorukazePlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) { plugin.restoreBossBars(event.getPlayer()); }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.removeBossBars(event.getPlayer());
        lastSweepFxMs.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onAirSwing(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || event.getAction() != Action.LEFT_CLICK_AIR) return;
        Player player = event.getPlayer();
        if (plugin.isYorukaze(player.getInventory().getItemInMainHand()) && player.getAttackCooldown() >= 0.85f) {
            playSweepFx(player);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onMeleeHit(EntityDamageByEntityEvent event) {
        if (event.getDamageSource().getDamageType() == DamageType.OUT_OF_WORLD) return;
        if (!(event.getDamager() instanceof Player player)) return;
        if (!(event.getEntity() instanceof LivingEntity target)) return;
        if (internalSkillDamageLock.contains(player.getUniqueId())) return;
        ItemStack held = player.getInventory().getItemInMainHand();
        if (!plugin.isYorukaze(held)) return;

        if (event.isCritical()) {
            playCritFx(player, target);
        } else if (event.getCause() == EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK
                || (player.getAttackCooldown() >= 0.85f && player.getFallDistance() <= 0.0f && !player.isSprinting())) {
            playSweepFx(player);
        }

        FileConfiguration c = plugin.getConfig();
        if (!c.getBoolean("passive2.enabled", true)) return;

        int requiredHits = Math.max(1, c.getInt("passive2.hits-required", 10));
        int current = plugin.getHitCounters().getOrDefault(player.getUniqueId(), 0) + 1;

        if (current >= requiredHits) {
            plugin.getHitCounters().put(player.getUniqueId(), 0);
            int bleedSec = Math.max(1, c.getInt("passive2.bleed-seconds", 5));
            double bleedDmg = Math.max(0.5, c.getDouble("passive2.bleed-damage", 1.0));
            double procDmg = bleedDmg + (getSharpnessBonus(held) * 0.5);
            plugin.dealTrueDamage(target, procDmg, player);
            applyFireAspect(held, target);
            plugin.applyBleed(target, bleedSec, bleedDmg, player.getUniqueId());
            player.sendActionBar(Component.text("KETSUEKI NO NOROI! Enemy is bleeding!", YorukazePlugin.CRIMSON));
            target.getWorld().playSound(target.getLocation(), Sound.ENTITY_PLAYER_HURT_SWEET_BERRY_BUSH, 1.0f, 0.8f);
        } else {
            plugin.getHitCounters().put(player.getUniqueId(), current);
        }
    }

    private double getStrengthBonus(Player player) {
        PotionEffect str = player.getPotionEffect(PotionEffectType.STRENGTH);
        return str != null ? (str.getAmplifier() + 1) * 3.0 : 0.0;
    }

    private double getSharpnessBonus(ItemStack weapon) {
        if (weapon == null) return 0.0;
        int lvl = weapon.getEnchantmentLevel(Enchantment.SHARPNESS);
        return lvl > 0 ? (0.5 * lvl) + 0.5 : 0.0;
    }

    private void applyFireAspect(ItemStack weapon, LivingEntity target) {
        if (weapon == null) return;
        int fire = weapon.getEnchantmentLevel(Enchantment.FIRE_ASPECT);
        if (fire > 0) target.setFireTicks(Math.max(target.getFireTicks(), fire * 80));
    }

    private void playCritFx(Player player, LivingEntity target) {
        World world = target.getWorld();
        Location hitLoc = target.getLocation().add(0, target.getHeight() * 0.55, 0);
        Vector fwd = player.getEyeLocation().getDirection().normalize();
        Vector right = fwd.clone().crossProduct(new Vector(0, 1, 0));
        right = right.lengthSquared() < 0.001 ? new Vector(1, 0, 0) : right.normalize();
        Vector up = right.clone().crossProduct(fwd).normalize();

        Particle.DustTransition critTrail = new Particle.DustTransition(Color.WHITE, Color.fromRGB(220, 38, 38), 2.0f);
        Particle.DustTransition violetTrail = new Particle.DustTransition(Color.fromRGB(192, 132, 252), Color.fromRGB(147, 51, 234), 1.8f);

        for (double s = -1.2; s <= 1.2; s += 0.14) {
            Location pt = hitLoc.clone().add(right.clone().multiply(s)).add(up.clone().multiply(s * 0.8));
            world.spawnParticle(Particle.DUST_COLOR_TRANSITION, pt, 2, 0.03, 0.03, 0.03, 0, critTrail);
            world.spawnParticle(Particle.END_ROD, pt, 1, 0.02, 0.02, 0.02, 0.02);
        }
        spawnRing(world, target.getLocation().add(0, 0.15, 0), 1.2, 18,
                new Particle.DustOptions(Color.fromRGB(192, 132, 252), 1.5f), Particle.SOUL_FIRE_FLAME);

        world.spawnParticle(Particle.CRIT, hitLoc, 22, 0.4, 0.45, 0.4, 0.3);
        world.spawnParticle(Particle.ENCHANTED_HIT, hitLoc, 20, 0.4, 0.45, 0.4, 0.25);
        world.spawnParticle(Particle.ELECTRIC_SPARK, hitLoc, 16, 0.35, 0.4, 0.35, 0.22);
        world.spawnParticle(Particle.CHERRY_LEAVES, hitLoc, 10, 0.5, 0.5, 0.5, 0.06);
        world.spawnParticle(Particle.DUST_COLOR_TRANSITION, hitLoc, 12, 0.3, 0.35, 0.3, 0, violetTrail);

        world.playSound(hitLoc, Sound.ENTITY_PLAYER_ATTACK_CRIT, 1.25f, 1.15f);
        world.playSound(hitLoc, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.05f, 1.65f);
        world.playSound(hitLoc, Sound.ENTITY_IRON_GOLEM_REPAIR, 0.42f, 2.0f);
        world.playSound(hitLoc, Sound.BLOCK_GRINDSTONE_USE, 0.35f, 2.0f);
        world.playSound(hitLoc, Sound.ENTITY_BREEZE_WIND_BURST, 0.55f, 1.75f);
    }

    private void playSweepFx(Player player) {
        long now = System.currentTimeMillis();
        if (now - lastSweepFxMs.getOrDefault(player.getUniqueId(), 0L) < 150L) return;
        lastSweepFxMs.put(player.getUniqueId(), now);

        World world = player.getWorld();
        Vector fwd = player.getEyeLocation().getDirection().setY(0);
        fwd = fwd.lengthSquared() < 0.001 ? new Vector(0, 0, 1) : fwd.normalize();
        Vector right = new Vector(-fwd.getZ(), 0, fwd.getX()).normalize();

        Particle.DustTransition sweepTrail = new Particle.DustTransition(Color.fromRGB(192, 132, 252), Color.fromRGB(220, 38, 38), 1.8f);
        Particle.DustOptions whiteEdge = new Particle.DustOptions(Color.WHITE, 1.4f);
        Location center = player.getLocation().add(0, 1.1, 0);

        for (double a = -1.2; a <= 1.2; a += 0.12) {
            double cos = Math.cos(a), sin = Math.sin(a);
            Location inner = center.clone().add(fwd.clone().multiply(cos * 2.15)).add(right.clone().multiply(sin * 2.15));
            Location outer = center.clone().add(fwd.clone().multiply(cos * 2.55)).add(right.clone().multiply(sin * 2.55));
            world.spawnParticle(Particle.DUST_COLOR_TRANSITION, inner, 2, 0.04, 0.04, 0.04, 0, sweepTrail);
            world.spawnParticle(Particle.DUST, outer, 1, 0.02, 0.02, 0.02, 0, whiteEdge);
            if (Math.abs(a) < 0.7) {
                world.spawnParticle(Particle.WITCH, inner, 1, 0.05, 0.05, 0.05, 0.03);
                world.spawnParticle(Particle.SOUL_FIRE_FLAME, outer, 1, 0.04, 0.04, 0.04, 0.02);
            }
        }
        Location front = center.clone().add(fwd.clone().multiply(2.0));
        world.spawnParticle(Particle.SWEEP_ATTACK, front, 2, 0.5, 0.2, 0.5, 0);
        world.spawnParticle(Particle.END_ROD, front, 5, 0.6, 0.25, 0.6, 0.04);
        world.spawnParticle(Particle.CHERRY_LEAVES, front, 8, 0.85, 0.35, 0.85, 0.05);

        world.playSound(center, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.15f, 1.45f);
        world.playSound(center, Sound.ENTITY_BREEZE_WIND_BURST, 0.5f, 1.8f);
        world.playSound(center, Sound.ENTITY_ARROW_SHOOT, 0.45f, 1.95f);
        world.playSound(center, Sound.ENTITY_IRON_GOLEM_REPAIR, 0.22f, 2.0f);
    }

    @EventHandler
    public void onKill(EntityDeathEvent event) {
        Player killer = event.getEntity().getKiller();
        if (killer == null || !plugin.isYorukaze(killer.getInventory().getItemInMainHand())) return;
        FileConfiguration c = plugin.getConfig();
        if (!c.getBoolean("passive1.enabled", true)) return;
        int strLevel = Math.max(1, c.getInt("passive1.kill-strength-level", 2));
        int strSec = Math.max(1, c.getInt("passive1.kill-strength-seconds", 5));
        killer.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, strSec * 20, strLevel - 1, true, false, true));
    }

    @EventHandler
    public void onOffhandPress(PlayerSwapHandItemsEvent event) {
        Player player = event.getPlayer();
        ItemStack held = event.getOffHandItem();
        if (!plugin.isYorukaze(held)) return;
        event.setCancelled(true);
        if (player.isSneaking()) triggerIaiSlash(player, held);
        else triggerRaijinsWrath(player, held);
    }

    private void triggerRaijinsWrath(Player player, ItemStack weapon) {
        FileConfiguration c = plugin.getConfig();
        if (!c.getBoolean("ability1.enabled", true)) return;

        UUID id = player.getUniqueId();
        int remainingCharges = plugin.getDashCharges().getOrDefault(id, 0);
        long windowEnd = plugin.getDashWindowExpiry().getOrDefault(id, 0L);

        if (remainingCharges > 0 && System.currentTimeMillis() < windowEnd) {
            performDash(player, weapon, c);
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
        performDash(player, weapon, c);

        if (totalDashes > 1) {
            plugin.getDashCharges().put(id, totalDashes - 1);
            plugin.getDashWindowExpiry().put(id, System.currentTimeMillis() + 6000L);
            player.sendActionBar(Component.text("RAIJIN'S WRATH: " + (totalDashes - 1) + " dash left [Press F]", YorukazePlugin.ACCENT_BRIGHT));
        }
        plugin.startAbility1Cooldown(player);
    }

    private void performDash(Player player, ItemStack weapon, FileConfiguration c) {
        double power = c.getDouble("ability1.dash-power", 1.6);
        double baseDashDmg = c.getDouble("ability1.dash-damage", 0.0);

        Vector dir = player.getLocation().getDirection().normalize().multiply(power);
        dir.setY(Math.max(dir.getY(), 0.28));
        player.setVelocity(dir);

        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.7f, 1.8f);
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.0f, 1.4f);
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_BREEZE_WIND_BURST, 0.65f, 1.6f);
        player.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, player.getLocation().add(0, 1, 0), 25, 0.4, 0.5, 0.4, 0.15);
        player.getWorld().spawnParticle(Particle.DUST, player.getLocation().add(0, 1, 0),
                18, 0.4, 0.4, 0.4, 0, new Particle.DustOptions(Color.fromRGB(192, 132, 252), 1.3f));

        if (baseDashDmg > 0) {
            double finalDashDmg = baseDashDmg + getStrengthBonus(player) + getSharpnessBonus(weapon);
            internalSkillDamageLock.add(player.getUniqueId());
            try {
                for (Entity nearby : player.getNearbyEntities(2.6, 2.2, 2.6)) {
                    if (nearby instanceof LivingEntity target && !nearby.equals(player)) {
                        plugin.dealTrueDamage(target, finalDashDmg, player);
                        applyFireAspect(weapon, target);
                    }
                }
            } finally {
                internalSkillDamageLock.remove(player.getUniqueId());
            }
        }
    }

    private void triggerIaiSlash(Player player, ItemStack weapon) {
        FileConfiguration c = plugin.getConfig();
        if (!c.getBoolean("ability2.enabled", true)) return;
        long cd = plugin.getAbility2RemainingSeconds(player);
        if (cd > 0) {
            player.sendActionBar(Component.text("Iai Slash on cooldown: " + cd + "s", NamedTextColor.RED));
            return;
        }

        double baseDamage = Math.max(0.5, c.getDouble("ability2.damage", 8.0));
        double finalDamage = baseDamage + getStrengthBonus(player) + getSharpnessBonus(weapon);
        int bleedSec = Math.max(1, c.getInt("ability2.bleed-seconds", 5));
        double bleedDmg = Math.max(0.5, c.getDouble("ability2.bleed-damage", 1.0));
        int sweepEdge = weapon != null ? weapon.getEnchantmentLevel(Enchantment.SWEEPING_EDGE) : 0;
        double range = Math.max(2.0, c.getDouble("ability2.range", 5.5)) + (sweepEdge * 0.5);
        double animSeconds = Math.max(0.3, Math.min(3.0, c.getDouble("ability2.animation-seconds", 0.5)));

        final int totalTicks = Math.max(6, (int) Math.round(animSeconds * 20.0));
        final int impactTick = Math.max(2, (int) Math.round(totalTicks * 0.65));

        World world = player.getWorld();
        Location originBase = player.getLocation().clone();
        Location originEye = player.getEyeLocation().clone();
        Vector flatForward = originBase.getDirection().setY(0);
        flatForward = flatForward.lengthSquared() < 0.001 ? new Vector(0, 0, 1) : flatForward.normalize();

        Vector forward = originEye.getDirection().normalize();
        Vector right = forward.clone().crossProduct(new Vector(0, 1, 0));
        right = right.lengthSquared() < 0.001 ? new Vector(1, 0, 0) : right.normalize();
        Vector up = right.clone().crossProduct(forward).normalize();

        List<LivingEntity> targets = new ArrayList<>();
        for (Entity entity : player.getNearbyEntities(range + 1.5, range, range + 1.5)) {
            if (!(entity instanceof LivingEntity target) || entity.equals(player)) continue;
            Location tc = target.getLocation().add(0, target.getHeight() * 0.5, 0);
            if (originEye.distance(tc) <= range + 1.2 && forward.dot(tc.toVector().subtract(originEye.toVector()).normalize()) >= 0.15) {
                targets.add(target);
            }
        }

        world.playSound(originBase, Sound.BLOCK_GRINDSTONE_USE, 0.75f, 1.95f);
        world.playSound(originBase, Sound.ENTITY_IRON_GOLEM_REPAIR, 0.5f, 2.0f);
        world.playSound(originBase, Sound.ENTITY_BREEZE_WIND_BURST, 0.8f, 1.6f);
        spawnRing(world, originBase.clone().add(0, 0.25, 0), 1.8, 28,
                new Particle.DustOptions(Color.fromRGB(192, 132, 252), 2.0f), Particle.END_ROD);
        plugin.startAbility2Cooldown(player);

        Particle.DustOptions whiteCore = new Particle.DustOptions(Color.WHITE, 2.2f);
        Particle.DustTransition violetToCrimson = new Particle.DustTransition(Color.fromRGB(192, 132, 252), Color.fromRGB(220, 38, 38), 2.7f);
        Particle.DustTransition whiteToViolet = new Particle.DustTransition(Color.WHITE, Color.fromRGB(147, 51, 234), 2.5f);

        final Vector fFwd = forward, fRight = right, fUp = up, fFlat = flatForward;

        new BukkitRunnable() {
            int tick = 0;
            @Override
            public void run() {
                if (!player.isOnline()) { cancel(); return; }
                double progress = (double) tick / totalTicks;

                if (progress <= 0.35) {
                    Location stanceLoc = originBase.clone().add(0, 0.4, 0);
                    world.spawnParticle(Particle.SOUL_FIRE_FLAME, stanceLoc, 6, 0.5, 0.25, 0.5, 0.03);
                    world.spawnParticle(Particle.WITCH, stanceLoc, 8, 0.6, 0.35, 0.6, 0.05);
                    world.spawnParticle(Particle.DUST_COLOR_TRANSITION, stanceLoc, 8, 0.5, 0.3, 0.5, 0, whiteToViolet);
                }

                if (progress >= 0.10 && progress <= 0.85) {
                    double sweep = (progress - 0.10) / 0.75;
                    double arcRadius = Math.max(3.2, range * 0.88);
                    double startAngle = -1.35 + (sweep * 2.15), endAngle = startAngle + 0.75;

                    if (tick == Math.max(1, (int) Math.round(totalTicks * 0.15)) || tick % 3 == 0) {
                        world.playSound(originBase, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.4f, 1.2f + (float) (sweep * 0.55));
                        world.playSound(originBase, Sound.ENTITY_ARROW_SHOOT, 0.65f, 1.9f);
                    }

                    Location slashOrigin = originEye.clone().add(fFwd.clone().multiply(0.8));
                    for (double a = startAngle; a <= endAngle; a += 0.08) {
                        double sin = Math.sin(a), cos = Math.cos(a);
                        for (double rFrac = 0.72; rFrac <= 1.04; rFrac += 0.16) {
                            double r = arcRadius * rFrac;
                            Vector reach = fFwd.clone().multiply(cos * r);

                            Location arc1 = slashOrigin.clone().add(reach).add(fRight.clone().multiply(sin * r * 0.95)).add(fUp.clone().multiply(sin * r * 0.45));
                            world.spawnParticle(Particle.DUST_COLOR_TRANSITION, arc1, 2, 0.06, 0.06, 0.06, 0, violetToCrimson);
                            if (rFrac > 0.95) {
                                world.spawnParticle(Particle.DUST, arc1, 1, 0.03, 0.03, 0.03, 0, whiteCore);
                                world.spawnParticle(Particle.END_ROD, arc1, 1, 0.04, 0.04, 0.04, 0.02);
                                world.spawnParticle(Particle.ENCHANTED_HIT, arc1, 1, 0.05, 0.05, 0.05, 0.05);
                            }

                            Location arc2 = slashOrigin.clone().add(reach).add(fRight.clone().multiply(-sin * r * 0.95)).add(fUp.clone().multiply(sin * r * 0.45));
                            world.spawnParticle(Particle.DUST_COLOR_TRANSITION, arc2, 2, 0.06, 0.06, 0.06, 0, whiteToViolet);
                            if (rFrac > 0.95) {
                                world.spawnParticle(Particle.ELECTRIC_SPARK, arc2, 2, 0.08, 0.08, 0.08, 0.06);
                                world.spawnParticle(Particle.CRIT, arc2, 2, 0.1, 0.1, 0.1, 0.12);
                                world.spawnParticle(Particle.SOUL_FIRE_FLAME, arc2, 1, 0.04, 0.04, 0.04, 0.02);
                            }
                        }
                    }

                    Location slashFront = originBase.clone().add(fFlat.clone().multiply(range * (0.45 + sweep * 0.55))).add(0, 1.1, 0);
                    world.spawnParticle(Particle.SWEEP_ATTACK, slashFront, 4, 1.8, 0.8, 1.8, 0);
                    world.spawnParticle(Particle.CHERRY_LEAVES, slashFront, 12, 2.2, 1.0, 2.2, 0.06);
                    world.spawnParticle(Particle.WITCH, slashFront, 10, 1.8, 0.7, 1.8, 0.05);
                    world.spawnParticle(Particle.CLOUD, slashFront.clone().add(0, -0.7, 0), 6, 1.6, 0.15, 1.6, 0.04);
                }

                if (tick == impactTick) {
                    Location centerBlast = originBase.clone().add(fFlat.clone().multiply(range * 0.65)).add(0, 0.3, 0);
                    spawnRing(world, centerBlast, Math.max(3.5, range * 0.85), 48,
                            new Particle.DustOptions(Color.fromRGB(220, 38, 38), 2.4f), Particle.SOUL_FIRE_FLAME);
                    world.spawnParticle(Particle.CLOUD, centerBlast, 28, 2.5, 0.25, 2.5, 0.12);
                    world.spawnParticle(Particle.CHERRY_LEAVES, centerBlast.clone().add(0, 1.2, 0), 35, 3.0, 1.4, 3.0, 0.08);

                    internalSkillDamageLock.add(player.getUniqueId());
                    try {
                        for (LivingEntity target : targets) {
                            if (!target.isValid() || target.isDead()) continue;
                            plugin.dealTrueDamage(target, finalDamage, player);
                            applyFireAspect(weapon, target);
                            plugin.applyBleed(target, bleedSec, bleedDmg, player.getUniqueId());
                            target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 10, 2, true, false, false));

                            Location base = target.getLocation();
                            for (double y = 0.2; y <= 3.8; y += 0.35) {
                                Location col = base.clone().add(0, y, 0);
                                world.spawnParticle(Particle.DUST_COLOR_TRANSITION, col, 6, 0.35, 0.15, 0.35, 0, violetToCrimson);
                                world.spawnParticle(Particle.END_ROD, col, 2, 0.2, 0.1, 0.2, 0.04);
                                world.spawnParticle(Particle.ELECTRIC_SPARK, col, 4, 0.4, 0.2, 0.4, 0.2);
                                world.spawnParticle(Particle.ENCHANTED_HIT, col, 3, 0.3, 0.15, 0.3, 0.1);
                            }
                            Location mid = base.clone().add(0, 1.2, 0);
                            world.spawnParticle(Particle.SWEEP_ATTACK, mid, 5, 0.6, 0.5, 0.6, 0);
                            world.spawnParticle(Particle.CRIT, mid, 25, 0.6, 0.8, 0.6, 0.35);
                            world.spawnParticle(Particle.CHERRY_LEAVES, mid, 22, 0.9, 0.8, 0.9, 0.1);
                        }
                    } finally {
                        internalSkillDamageLock.remove(player.getUniqueId());
                    }

                    world.playSound(centerBlast, Sound.ENTITY_PLAYER_ATTACK_CRIT, 1.5f, 0.9f);
                    world.playSound(centerBlast, Sound.ENTITY_IRON_GOLEM_REPAIR, 0.65f, 2.0f);
                    world.playSound(centerBlast, Sound.ENTITY_BREEZE_WIND_BURST, 1.0f, 1.25f);
                    world.playSound(centerBlast, Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 0.9f, 1.4f);
                }

                if (tick == totalTicks - 1) {
                    world.playSound(player.getLocation(), Sound.BLOCK_ANVIL_LAND, 0.25f, 2.0f);
                    world.playSound(player.getLocation(), Sound.ENTITY_IRON_GOLEM_REPAIR, 0.35f, 1.85f);
                }

                if (tick >= totalTicks) cancel();
                tick++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private void spawnRing(World world, Location center, double radius, int points, Particle.DustOptions dust, Particle accent) {
        for (int i = 0; i < points; i++) {
            double angle = (2 * Math.PI * i) / points;
            Location p = center.clone().add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
            world.spawnParticle(Particle.DUST, p, 2, 0.08, 0.08, 0.08, 0, dust);
            if (i % 2 == 0) world.spawnParticle(accent, p, 1, 0.05, 0.05, 0.05, 0.03);
        }
    }
}
