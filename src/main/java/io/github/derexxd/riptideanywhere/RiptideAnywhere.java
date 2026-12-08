package io.github.derexxd.riptideanywhere;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.Statistic;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerRiptideEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public class RiptideAnywhere extends JavaPlugin implements Listener {
    private Material offhandItem;
    private long chargeTicks;
    private int cooldownTicks;
    private double powerMultiplier;
    private int riptideTicks;
    private float riptideDamage;
    private Method startRiptideMethod;
    private Set<UUID> charging = new HashSet<>();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        offhandItem = Material.matchMaterial(getConfig().getString("offhand-item", "WATER_BUCKET"));
        if (offhandItem == null) {
            offhandItem = Material.WATER_BUCKET;
        }
        chargeTicks = Math.max(0, getConfig().getLong("charge-ticks", 10));
        cooldownTicks = Math.max(0, getConfig().getInt("cooldown-ticks", 20));
        powerMultiplier = getConfig().getDouble("power-multiplier", 1.0);
        riptideTicks = getConfig().getInt("riptide-ticks", 20);
        riptideDamage = (float) getConfig().getDouble("riptide-damage", 8.0);
        try {
            startRiptideMethod = HumanEntity.class.getMethod("startRiptideAttack", int.class, float.class, ItemStack.class);
        } catch (NoSuchMethodException ignored) {
        }
        getServer().getPluginManager().registerEvents(this, this);
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) return;

        Player player = event.getPlayer();
        ItemStack main = player.getInventory().getItemInMainHand();
        ItemStack off = player.getInventory().getItemInOffHand();
        if (main.getType() != Material.TRIDENT || off.getType() != offhandItem) return;

        int level = main.getEnchantmentLevel(Enchantment.RIPTIDE);
        if (level <= 0) return;

        if (player.getLocation().getBlock().getType() == Material.WATER) return;
        if (player.getWorld().hasStorm() && player.getWorld().getHighestBlockYAt(player.getLocation()) <= player.getLocation().getBlockY()) return;

        event.setCancelled(true);
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (player.hasCooldown(Material.TRIDENT)) return;
        if (!charging.add(player.getUniqueId())) return;

        player.getWorld().playSound(player.getLocation(), Sound.BLOCK_WATER_AMBIENT, 0.8f, 1.4f);
        player.getWorld().spawnParticle(Particle.WATER_SPLASH, player.getLocation().add(0, 1.0, 0), 12, 0.35, 0.35, 0.35, 0.1);

        Bukkit.getScheduler().runTaskLater(this, () -> {
            charging.remove(player.getUniqueId());
            if (!player.isOnline()) return;
            ItemStack held = player.getInventory().getItemInMainHand();
            ItemStack offhand = player.getInventory().getItemInOffHand();
            if (held.getType() != Material.TRIDENT || offhand.getType() != offhandItem) return;
            int riptide = held.getEnchantmentLevel(Enchantment.RIPTIDE);
            if (riptide <= 0) return;

            double speed = 3.0 * ((1.0 + riptide) / 4.0) * powerMultiplier;
            Vector velocity = player.getLocation().getDirection().normalize().multiply(speed);
            if (player.isOnGround() && velocity.getY() < 0.4) {
                velocity.setY(0.4);
            }

            player.setFallDistance(0);
            player.setVelocity(velocity);
            if (cooldownTicks > 0) {
                player.setCooldown(Material.TRIDENT, cooldownTicks);
            }
            if (startRiptideMethod != null) {
                try {
                    startRiptideMethod.invoke(player, riptideTicks, riptideDamage, held);
                } catch (Exception ignored) {
                }
            }
            Bukkit.getPluginManager().callEvent(new PlayerRiptideEvent(player, held));

            Sound sound = riptide >= 3 ? Sound.ITEM_TRIDENT_RIPTIDE_3 : riptide == 2 ? Sound.ITEM_TRIDENT_RIPTIDE_2 : Sound.ITEM_TRIDENT_RIPTIDE_1;
            player.getWorld().playSound(player.getLocation(), sound, 1.0f, 1.0f);
            player.getWorld().spawnParticle(Particle.WATER_SPLASH, player.getLocation().add(0, 1.0, 0), 20, 0.4, 0.4, 0.4, 0.2);
            player.incrementStatistic(Statistic.USE_ITEM, Material.TRIDENT);

            if (player.getGameMode() != GameMode.CREATIVE && held.getItemMeta() instanceof Damageable) {
                ItemMeta meta = held.getItemMeta();
                Damageable damageable = (Damageable) meta;
                damageable.setDamage(damageable.getDamage() + 1);
                held.setItemMeta(meta);
            }
        }, chargeTicks);
    }
}
