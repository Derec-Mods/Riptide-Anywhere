package io.github.derexxd.riptideanywhere;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.DiggingAction;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerDigging;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerChangeGameState;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerChangeGameState.Reason;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.Statistic;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRiptideEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class RiptideAnywhere extends JavaPlugin implements Listener {
    private Material offhandItem;
    private long minChargeMs;
    private double powerMultiplier;
    private int riptideTicks;
    private float riptideDamage;
    private Method startRiptideMethod;
    private Set<UUID> fakeRaining = new HashSet<>();
    private Map<UUID, Long> chargeStart = new HashMap<>();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        offhandItem = Material.matchMaterial(getConfig().getString("offhand-item", "WATER_BUCKET"));
        if (offhandItem == null) {
            offhandItem = Material.WATER_BUCKET;
        }
        minChargeMs = Math.max(0, getConfig().getLong("charge-ticks", 10)) * 50L;
        powerMultiplier = getConfig().getDouble("power-multiplier", 1.0);
        riptideTicks = getConfig().getInt("riptide-ticks", 20);
        riptideDamage = (float) getConfig().getDouble("riptide-damage", 8.0);
        try {
            startRiptideMethod = HumanEntity.class.getMethod("startRiptideAttack", int.class, float.class, ItemStack.class);
        } catch (NoSuchMethodException ignored) {
        }
        getServer().getPluginManager().registerEvents(this, this);
        PacketEvents.getAPI().getEventManager().registerListener(new PacketListenerAbstract() {
            @Override
            public void onPacketReceive(PacketReceiveEvent event) {
                if (event.getPacketType() != PacketType.Play.Client.PLAYER_DIGGING) return;
                WrapperPlayClientPlayerDigging packet = new WrapperPlayClientPlayerDigging(event);
                if (packet.getAction() != DiggingAction.RELEASE_USE_ITEM) return;
                Player player = event.getPlayer();
                if (player == null || !fakeRaining.contains(player.getUniqueId())) return;
                Bukkit.getScheduler().runTask(RiptideAnywhere.this, () -> launchRiptide(player));
            }
        });
    }

    private void launchRiptide(Player player) {
        Long started = chargeStart.remove(player.getUniqueId());
        if (started == null || System.currentTimeMillis() - started < minChargeMs) return;
        if (!player.isOnline() || player.isInsideVehicle() || !isHoldingRiptidePair(player)) return;
        ItemStack held = player.getInventory().getItemInMainHand();
        int riptide = held.getEnchantmentLevel(Enchantment.RIPTIDE);
        if (riptide <= 0) return;
        if (held.getItemMeta() instanceof Damageable && held.getType().getMaxDurability() - ((Damageable) held.getItemMeta()).getDamage() <= 1) return;

        double speed = 3.0 * ((1.0 + riptide) / 4.0) * powerMultiplier;
        Vector velocity = player.getLocation().getDirection().normalize().multiply(speed);
        if (player.isOnGround() && velocity.getY() < 0.4) {
            velocity.setY(0.4);
        }

        player.setFallDistance(0);
        player.setVelocity(velocity);
        if (startRiptideMethod != null) {
            try {
                startRiptideMethod.invoke(player, riptideTicks, riptideDamage, held);
            } catch (Exception ignored) {
            }
        }
        Bukkit.getPluginManager().callEvent(new PlayerRiptideEvent(player, held));

        Sound sound = riptide >= 3 ? Sound.ITEM_TRIDENT_RIPTIDE_3 : riptide == 2 ? Sound.ITEM_TRIDENT_RIPTIDE_2 : Sound.ITEM_TRIDENT_RIPTIDE_1;
        player.getWorld().playSound(player.getLocation(), sound, 1.0f, 1.0f);
        player.incrementStatistic(Statistic.USE_ITEM, Material.TRIDENT);

        if (player.getGameMode() != GameMode.CREATIVE && held.getItemMeta() instanceof Damageable) {
            ItemMeta meta = held.getItemMeta();
            Damageable damageable = (Damageable) meta;
            damageable.setDamage(damageable.getDamage() + 1);
            held.setItemMeta(meta);
        }
    }

    private boolean isHoldingRiptidePair(Player player) {
        ItemStack main = player.getInventory().getItemInMainHand();
        ItemStack off = player.getInventory().getItemInOffHand();
        return main.getType() == Material.TRIDENT
                && main.getEnchantmentLevel(Enchantment.RIPTIDE) > 0
                && off.getType() == offhandItem;
    }

    private void updateRain(Player player) {
        boolean shouldRain = isHoldingRiptidePair(player) && !player.getWorld().hasStorm();
        UUID id = player.getUniqueId();
        if (shouldRain && fakeRaining.add(id)) {
            PacketEvents.getAPI().getPlayerManager().sendPacket(player, new WrapperPlayServerChangeGameState(Reason.BEGIN_RAINING, 0f));
        } else if (!shouldRain && fakeRaining.remove(id)) {
            if (!player.getWorld().hasStorm()) {
                PacketEvents.getAPI().getPlayerManager().sendPacket(player, new WrapperPlayServerChangeGameState(Reason.END_RAINING, 0f));
            }
        }
    }

    private void scheduleUpdate(Player player) {
        Bukkit.getScheduler().runTask(this, () -> {
            if (player.isOnline()) updateRain(player);
        });
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Player player = event.getPlayer();
        if (!isHoldingRiptidePair(player)) return;
        if (event.getHand() == EquipmentSlot.OFF_HAND && event.getAction() == Action.RIGHT_CLICK_BLOCK) {
            event.setCancelled(true);
        } else if (event.getHand() == EquipmentSlot.HAND && fakeRaining.contains(player.getUniqueId())) {
            chargeStart.put(player.getUniqueId(), System.currentTimeMillis());
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        scheduleUpdate(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        fakeRaining.remove(event.getPlayer().getUniqueId());
        chargeStart.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onItemHeld(PlayerItemHeldEvent event) {
        scheduleUpdate(event.getPlayer());
    }

    @EventHandler
    public void onSwap(PlayerSwapHandItemsEvent event) {
        scheduleUpdate(event.getPlayer());
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent event) {
        scheduleUpdate(event.getPlayer());
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (event.getWhoClicked() instanceof Player) {
            scheduleUpdate((Player) event.getWhoClicked());
        }
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (event.getPlayer() instanceof Player) {
            scheduleUpdate((Player) event.getPlayer());
        }
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        fakeRaining.remove(event.getPlayer().getUniqueId());
        scheduleUpdate(event.getPlayer());
    }
}
