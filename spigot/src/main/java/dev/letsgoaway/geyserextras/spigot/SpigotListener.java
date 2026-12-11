package dev.letsgoaway.geyserextras.spigot;


import com.github.retrooper.packetevents.wrapper.play.server.*;
import dev.letsgoaway.geyserextras.core.ExtrasPlayer;
import dev.letsgoaway.geyserextras.core.GeyserExtras;
import dev.letsgoaway.geyserextras.core.injectors.GeyserHandler;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Material;
import org.bukkit.SoundCategory;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.*;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

import static dev.letsgoaway.geyserextras.core.GeyserExtras.SERVER;

public class SpigotListener implements Listener {
    public static final List<String> cropTypes = Arrays.asList(
            "WHEAT",
            "WHEAT_SEEDS",
            "SEEDS",
            "CROPS",
            "CARROT",
            "CARROTS",
            "CARROT_ITEM",
            "POTATO",
            "POTATOES",
            "POTATO_ITEM",
            "BEETROOT",
            "BEETROOT_SEEDS",
            "BEETROOT_BLOCK",
            "BEETROOTS",
            "MELON_SEEDS",
            "MELON_STEM",
            "PUMPKIN_SEEDS",
            "PUMPKIN_STEM"
    );

    private static boolean cropEnabled() {
        try {
            return GeyserExtrasSpigot.SPIGOT.getPlatformConfig().isEnableCropSoundWorkaround();
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static void stopSoundForBlock(String blockName, Player player) {
        player.stopSound("minecraft:dig." + blockName);
        player.stopSound("minecraft:use." + blockName);
        player.stopSound("minecraft:step." + blockName);
        player.stopSound("minecraft:land." + blockName);
        player.stopSound("minecraft:jump." + blockName);
        player.stopSound("minecraft:hit." + blockName);
        player.stopSound("minecraft:fall." + blockName);
    }

    public static void cropStop(Player player) {
        stopSoundForBlock("grass", player);
        stopSoundForBlock("gravel", player);
        stopSoundForBlock("dirt", player);
        player.stopSound("minecraft:block.crop.break");
        player.stopSound("minecraft:item.crop.plant");
    }

    private void stopGrassSounds(Player source) {
        for (ExtrasPlayer ep : GeyserExtras.GE.connections.values()) {
            if (!(ep instanceof SpigotExtrasPlayer bplayer) || bplayer.player == null) continue;
            Player p = bplayer.player;
            if (!source.getWorld().equals(p.getWorld())) continue;
            if (48.0 < Math.abs(p.getLocation().distance(source.getLocation()))) continue;
            cropStop(p);
            SERVER.getTickUtil().runIn(2L, () -> cropStop(p), bplayer);
        }
    }

    @EventHandler
    public void onPlayerLogin(PlayerLoginEvent event) {

    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        GeyserExtrasSpigot.CORE.onJavaPlayerJoin(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        onPlayerLeave(event.getPlayer());
    }

    @EventHandler
    public void onPlayerKick(PlayerKickEvent event) {
        onPlayerLeave(event.getPlayer());
    }

    @EventHandler
    public void onPlayerBlockPlace(BlockPlaceEvent ev) {
        Player player = ev.getPlayer();
        boolean isCrop = cropTypes.contains(ev.getBlock().getType().name());
        if (isCrop && cropEnabled()) {
            // 1.x parity：补播 Java 作物的种植音，并清掉基岩端的 dig.grass/dirt 音
            player.getWorld().playSound(ev.getBlockPlaced().getLocation(),
                    "plant.crop", SoundCategory.BLOCKS, 0.85f,
                    ThreadLocalRandom.current().nextBoolean() ? 1.0f : 1.2f);
            stopGrassSounds(player);
        }

        // Java Only Block Placement (ported from v1.0)
        ExtrasPlayer user = ExtrasPlayer.get(player.getUniqueId());
        if (user instanceof SpigotExtrasPlayer extrasPlayer) {
            if (GeyserExtrasSpigot.SPIGOT.getPlatformConfig().isEnableJavaOnlyBlockPlacement()) {
                Block block = ev.getBlockPlaced();
                double interactionRange = extrasPlayer.getSession().getPlayerEntity().getBlockInteractionRange();

                if (block.getType().equals(Material.AIR) || ev.getBlockAgainst().getType().equals(Material.AIR)) {
                    ev.setCancelled(true);
                } else {
                    RayTraceResult blockCast = player.rayTraceBlocks(interactionRange, FluidCollisionMode.ALWAYS);

                    if (blockCast != null) {
                        ev.setCancelled(!block.equals(blockCast.getHitBlock()));
                    }
                }
                if (ev.isCancelled()) {
                    block.setType(Material.AIR);
                    Vector velocity = player.getVelocity().clone();
                    player.teleport(player.getLocation());
                    SERVER.getTickUtil().runIn(2L, () -> {
                        player.setVelocity(velocity);
                    }, extrasPlayer);
                    player.updateInventory();
                }
            }
        }
    }

    @EventHandler
    public void onPlayerBlockBreak(BlockBreakEvent ev) {
        if (!cropEnabled()) return;
        Block block = ev.getBlock();
        if (!cropTypes.contains(block.getType().name())) return;
        // 1.x parity：基岩端有音效但不播，补播 Java 的作物破坏音
        ev.getPlayer().getWorld().playSound(block.getLocation(),
                "block.bamboo_sapling.break", SoundCategory.BLOCKS, 0.9f, 1.0f);
        stopGrassSounds(ev.getPlayer());
    }

    @EventHandler
    public void onPlayerInteract(org.bukkit.event.player.PlayerInteractEvent ev) {
        if (!cropEnabled()) return;
        if (ev.getMaterial() != null && cropTypes.contains(ev.getMaterial().name())) {
            stopGrassSounds(ev.getPlayer());
        }
    }

    public void onPlayerLeave(Player player) {
        GeyserExtrasSpigot.CORE.onJavaPlayerLeave(player.getUniqueId());
    }
}
