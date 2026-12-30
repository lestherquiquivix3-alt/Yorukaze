package com.example.yorukaze;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.util.List;

public class ConfigGui {

    private final YorukazePlugin plugin;
    private static final ClickCallback.Options CB_OPTS = ClickCallback.Options.builder()
            .uses(-1)
            .lifetime(Duration.ofMinutes(10))
            .build();

    public ConfigGui(YorukazePlugin plugin) {
        this.plugin = plugin;
    }

    public void open(Player player) {
        List<ActionButton> buttons = List.of(
                menuBtn("Passive 1: Yoru no Kage", "Speed, Weaving, Night Invis & Kill Strength",
                        p -> openPassive1(p)),
                menuBtn("Passive 2: Blood Curse", "Hits required, bleed duration & damage",
                        p -> openPassive2(p)),
                menuBtn("Ability 1: Raijin's Wrath", "Cooldown, dashes, power, dash damage & Speed",
                        p -> openAbility1(p)),
                menuBtn("Ability 2: Iai Slash", "Cooldown, slash damage, bleed, range & animation time",
                        p -> openAbility2(p)),
                menuBtn("Weapon Stats & 1/1", "Attack damage, speed & 1/1 claim limit",
                        p -> openWeaponStats(p)),
                menuBtn("Sync Online Blades", "Refresh Yorukaze lore & stats for online players",
                        p -> {
                            plugin.syncAllOnlineYorukaze();
                            p.sendMessage(Component.text("Synced all online Yorukaze blades!", NamedTextColor.GREEN));
                            p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.8f, 1.2f);
                            open(p);
                        })
        );

        ActionButton closeBtn = ActionButton.create(
                Component.text("Done", NamedTextColor.GRAY),
                null,
                120,
                null
        );

        Dialog main = Dialog.create(b -> b.empty()
                .base(DialogBase.builder(Component.text("Yorukaze Config", YorukazePlugin.ACCENT_BRIGHT, TextDecoration.BOLD))
                        .canCloseWithEscape(true)
                        .pause(false)
                        .afterAction(DialogBase.DialogAfterAction.CLOSE)
                        .body(List.of(
                                DialogBody.plainMessage(Component.text("Choose a category to edit with sliders & toggles.", NamedTextColor.GRAY)),
                                DialogBody.plainMessage(Component.text("Made by Les13", YorukazePlugin.ACCENT_DARK))
                        ))
                        .build())
                .type(DialogType.multiAction(buttons, closeBtn, 2))
        );

        player.showDialog(main);
    }

    private void openPassive1(Player player) {
        FileConfiguration c = plugin.getConfig();
        Dialog dialog = Dialog.create(b -> b.empty()
                .base(DialogBase.builder(Component.text("Passive 1: Yoru no Kage", YorukazePlugin.ACCENT_BRIGHT, TextDecoration.BOLD))
                        .canCloseWithEscape(true)
                        .pause(false)
                        .afterAction(DialogBase.DialogAfterAction.CLOSE)
                        .inputs(List.of(
                                DialogInput.bool("enabled", Component.text("Enable Passive 1")).initial(c.getBoolean("passive1.enabled", true)).build(),
                                DialogInput.numberRange("speed", Component.text("Speed Level"), 1f, 5f).step(1f).initial(clamp(c.getInt("passive1.speed-level", 2), 1f, 5f)).width(240).build(),
                                DialogInput.numberRange("weaving", Component.text("Weaving Level"), 1f, 5f).step(1f).initial(clamp(c.getInt("passive1.weaving-level", 2), 1f, 5f)).width(240).build(),
                                DialogInput.bool("invis", Component.text("Nighttime Invisibility")).initial(c.getBoolean("passive1.night-invisibility", true)).build(),
                                DialogInput.numberRange("str_lvl", Component.text("Kill Strength Level"), 1f, 5f).step(1f).initial(clamp(c.getInt("passive1.kill-strength-level", 2), 1f, 5f)).width(240).build(),
                                DialogInput.numberRange("str_sec", Component.text("Kill Strength Seconds"), 1f, 30f).step(1f).initial(clamp(c.getInt("passive1.kill-strength-seconds", 5), 1f, 30f)).width(240).build()
                        ))
                        .build())
                .type(saveBackType((view, p) -> {
                    c.set("passive1.enabled", readBool(view, "enabled", true));
                    c.set("passive1.speed-level", readInt(view, "speed", 2));
                    c.set("passive1.weaving-level", readInt(view, "weaving", 2));
                    c.set("passive1.night-invisibility", readBool(view, "invis", true));
                    c.set("passive1.kill-strength-level", readInt(view, "str_lvl", 2));
                    c.set("passive1.kill-strength-seconds", readInt(view, "str_sec", 5));
                }))
        );
        player.showDialog(dialog);
    }

    private void openPassive2(Player player) {
        FileConfiguration c = plugin.getConfig();
        Dialog dialog = Dialog.create(b -> b.empty()
                .base(DialogBase.builder(Component.text("Passive 2: Ketsueki no Noroi", YorukazePlugin.ACCENT_BRIGHT, TextDecoration.BOLD))
                        .canCloseWithEscape(true)
                        .pause(false)
                        .afterAction(DialogBase.DialogAfterAction.CLOSE)
                        .inputs(List.of(
                                DialogInput.bool("enabled", Component.text("Enable Passive 2 (Blood Curse)")).initial(c.getBoolean("passive2.enabled", true)).build(),
                                DialogInput.numberRange("hits", Component.text("Hits Required"), 1f, 30f).step(1f).initial(clamp(c.getInt("passive2.hits-required", 10), 1f, 30f)).width(240).build(),
                                DialogInput.numberRange("bleed_sec", Component.text("Bleed Duration (s)"), 1f, 20f).step(1f).initial(clamp(c.getInt("passive2.bleed-seconds", 5), 1f, 20f)).width(240).build(),
                                DialogInput.numberRange("bleed_dmg", Component.text("Bleed Damage (HP/s)"), 0.5f, 10f).step(0.5f).initial(clamp((float) c.getDouble("passive2.bleed-damage", 1.0), 0.5f, 10f)).width(240).build()
                        ))
                        .build())
                .type(saveBackType((view, p) -> {
                    c.set("passive2.enabled", readBool(view, "enabled", true));
                    c.set("passive2.hits-required", readInt(view, "hits", 10));
                    c.set("passive2.bleed-seconds", readInt(view, "bleed_sec", 5));
                    c.set("passive2.bleed-damage", readDouble(view, "bleed_dmg", 1.0));
                }))
        );
        player.showDialog(dialog);
    }

    private void openAbility1(Player player) {
        FileConfiguration c = plugin.getConfig();
        Dialog dialog = Dialog.create(b -> b.empty()
                .base(DialogBase.builder(Component.text("Ability 1: Raijin's Wrath", YorukazePlugin.ACCENT_BRIGHT, TextDecoration.BOLD))
                        .canCloseWithEscape(true)
                        .pause(false)
                        .afterAction(DialogBase.DialogAfterAction.CLOSE)
                        .inputs(List.of(
                                DialogInput.bool("enabled", Component.text("Enable Raijin's Wrath")).initial(c.getBoolean("ability1.enabled", true)).build(),
                                DialogInput.numberRange("cd", Component.text("Cooldown (seconds)"), 1f, 300f).step(1f).initial(clamp(c.getInt("ability1.cooldown-seconds", 60), 1f, 300f)).width(240).build(),
                                DialogInput.numberRange("dashes", Component.text("Dash Charges"), 1f, 5f).step(1f).initial(clamp(c.getInt("ability1.dashes", 2), 1f, 5f)).width(240).build(),
                                DialogInput.numberRange("power", Component.text("Dash Power"), 0.5f, 3.5f).step(0.1f).initial(clamp((float) c.getDouble("ability1.dash-power", 1.6), 0.5f, 3.5f)).width(240).build(),
                                DialogInput.numberRange("dmg", Component.text("Dash Damage (HP)"), 0f, 20f).step(0.5f).initial(clamp((float) c.getDouble("ability1.dash-damage", 0.0), 0f, 20f)).width(240).build(),
                                DialogInput.numberRange("spd_lvl", Component.text("Speed Level"), 1f, 5f).step(1f).initial(clamp(c.getInt("ability1.speed-level", 3), 1f, 5f)).width(240).build(),
                                DialogInput.numberRange("spd_sec", Component.text("Speed Duration (s)"), 1f, 20f).step(1f).initial(clamp(c.getInt("ability1.speed-seconds", 4), 1f, 20f)).width(240).build()
                        ))
                        .build())
                .type(saveBackType((view, p) -> {
                    c.set("ability1.enabled", readBool(view, "enabled", true));
                    c.set("ability1.cooldown-seconds", readInt(view, "cd", 60));
                    c.set("ability1.dashes", readInt(view, "dashes", 2));
                    c.set("ability1.dash-power", readDouble(view, "power", 1.6));
                    c.set("ability1.dash-damage", readDouble(view, "dmg", 0.0));
                    c.set("ability1.speed-level", readInt(view, "spd_lvl", 3));
                    c.set("ability1.speed-seconds", readInt(view, "spd_sec", 4));
                }))
        );
        player.showDialog(dialog);
    }

    private void openAbility2(Player player) {
        FileConfiguration c = plugin.getConfig();
        Dialog dialog = Dialog.create(b -> b.empty()
                .base(DialogBase.builder(Component.text("Ability 2: Iai Slash", YorukazePlugin.ACCENT_BRIGHT, TextDecoration.BOLD))
                        .canCloseWithEscape(true)
                        .pause(false)
                        .afterAction(DialogBase.DialogAfterAction.CLOSE)
                        .inputs(List.of(
                                DialogInput.bool("enabled", Component.text("Enable Iai Slash")).initial(c.getBoolean("ability2.enabled", true)).build(),
                                DialogInput.numberRange("cd", Component.text("Cooldown (seconds)"), 1f, 300f).step(1f).initial(clamp(c.getInt("ability2.cooldown-seconds", 90), 1f, 300f)).width(240).build(),
                                DialogInput.numberRange("dmg", Component.text("Slash Damage (HP, 2 = 1 Heart)"), 1f, 30f).step(0.5f).initial(clamp((float) c.getDouble("ability2.damage", 8.0), 1f, 30f)).width(240).build(),
                                DialogInput.numberRange("bleed_sec", Component.text("Bleed Duration (s)"), 1f, 20f).step(1f).initial(clamp(c.getInt("ability2.bleed-seconds", 5), 1f, 20f)).width(240).build(),
                                DialogInput.numberRange("bleed_dmg", Component.text("Bleed Damage (HP/s)"), 0.5f, 10f).step(0.5f).initial(clamp((float) c.getDouble("ability2.bleed-damage", 1.0), 0.5f, 10f)).width(240).build(),
                                DialogInput.numberRange("range", Component.text("Slash Range (Blocks)"), 2f, 12f).step(0.5f).initial(clamp((float) c.getDouble("ability2.range", 5.5), 2f, 12f)).width(240).build(),
                                DialogInput.numberRange("anim_sec", Component.text("Slash Animation Duration (s)"), 0.3f, 3.0f).step(0.1f).initial(clamp((float) c.getDouble("ability2.animation-seconds", 0.5), 0.3f, 3.0f)).width(240).build()
                        ))
                        .build())
                .type(saveBackType((view, p) -> {
                    c.set("ability2.enabled", readBool(view, "enabled", true));
                    c.set("ability2.cooldown-seconds", readInt(view, "cd", 90));
                    c.set("ability2.damage", readDouble(view, "dmg", 8.0));
                    c.set("ability2.bleed-seconds", readInt(view, "bleed_sec", 5));
                    c.set("ability2.bleed-damage", readDouble(view, "bleed_dmg", 1.0));
                    c.set("ability2.range", readDouble(view, "range", 5.5));
                    c.set("ability2.animation-seconds", readDouble(view, "anim_sec", 0.5));
                }))
        );
        player.showDialog(dialog);
    }

    private void openWeaponStats(Player player) {
        FileConfiguration c = plugin.getConfig();
        Dialog dialog = Dialog.create(b -> b.empty()
                .base(DialogBase.builder(Component.text("Weapon Stats & 1/1 Limit", YorukazePlugin.ACCENT_BRIGHT, TextDecoration.BOLD))
                        .canCloseWithEscape(true)
                        .pause(false)
                        .afterAction(DialogBase.DialogAfterAction.CLOSE)
                        .inputs(List.of(
                                DialogInput.numberRange("atk_dmg", Component.text("Attack Damage"), 1f, 30f).step(0.5f).initial(clamp((float) c.getDouble("weapon.attack-damage", 8.0), 1f, 30f)).width(240).build(),
                                DialogInput.numberRange("atk_spd", Component.text("Attack Speed"), 0.5f, 4f).step(0.1f).initial(clamp((float) c.getDouble("weapon.attack-speed", 1.6), 0.5f, 4f)).width(240).build(),
                                DialogInput.bool("one_of_one", Component.text("Enforce 1/1 Weapon Limit")).initial(c.getBoolean("weapon.enforce-one-of-one", true)).build(),
                                DialogInput.bool("claimed", Component.text("Already Claimed (turn OFF to reset)")).initial(c.getBoolean("weapon.claimed", false)).build()
                        ))
                        .build())
                .type(saveBackType((view, p) -> {
                    c.set("weapon.attack-damage", readDouble(view, "atk_dmg", 8.0));
                    c.set("weapon.attack-speed", readDouble(view, "atk_spd", 1.6));
                    c.set("weapon.enforce-one-of-one", readBool(view, "one_of_one", true));
                    c.set("weapon.claimed", readBool(view, "claimed", false));
                }))
        );
        player.showDialog(dialog);
    }

    private ActionButton menuBtn(String label, String tooltip, java.util.function.Consumer<Player> onClick) {
        return ActionButton.create(
                Component.text(label, NamedTextColor.WHITE),
                Component.text(tooltip, NamedTextColor.GRAY),
                170,
                DialogAction.customClick((view, audience) -> {
                    if (audience instanceof Player p) {
                        Bukkit.getScheduler().runTask(plugin, () -> onClick.accept(p));
                    }
                }, CB_OPTS)
        );
    }

    private DialogType saveBackType(java.util.function.BiConsumer<DialogResponseView, Player> saver) {
        ActionButton save = ActionButton.create(
                Component.text("Save & Back", NamedTextColor.GREEN, TextDecoration.BOLD),
                Component.text("Saves changes and updates held blades", NamedTextColor.GRAY),
                140,
                DialogAction.customClick((view, audience) -> {
                    if (audience instanceof Player p) {
                        Bukkit.getScheduler().runTask(plugin, () -> {
                            saver.accept(view, p);
                            plugin.saveConfig();
                            plugin.syncAllOnlineYorukaze();
                            p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.8f, 1.3f);
                            p.sendMessage(Component.text("Yorukaze settings saved!", NamedTextColor.GREEN));
                            open(p);
                        });
                    }
                }, CB_OPTS)
        );
        ActionButton cancel = ActionButton.create(
                Component.text("Back", NamedTextColor.RED),
                null,
                140,
                DialogAction.customClick((view, audience) -> {
                    if (audience instanceof Player p) {
                        Bukkit.getScheduler().runTask(plugin, () -> open(p));
                    }
                }, CB_OPTS)
        );
        return DialogType.confirmation(save, cancel);
    }

    private float clamp(float val, float min, float max) {
        return Math.max(min, Math.min(max, val));
    }

    private int readInt(DialogResponseView view, String key, int fallback) {
        Float f = view.getFloat(key);
        return f == null ? fallback : Math.round(f);
    }

    private double readDouble(DialogResponseView view, String key, double fallback) {
        Float f = view.getFloat(key);
        return f == null ? fallback : Math.round(f * 100.0) / 100.0;
    }

    private boolean readBool(DialogResponseView view, String key, boolean fallback) {
        Boolean b = view.getBoolean(key);
        return b == null ? fallback : b;
    }
}
