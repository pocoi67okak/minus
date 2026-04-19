package com.minus;

import org.bukkit.Location;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.inventory.EquipmentSlot;

public class MineListener implements Listener {

    private final MinusPlugin plugin;
    private final MineManager mineManager;

    public MineListener(MinusPlugin plugin, MineManager mineManager) {
        this.plugin = plugin;
        this.mineManager = mineManager;
    }

    /**
     * Handles placing a mine when right-clicking a block with the mine item.
     */
    @EventHandler
    public void onPlayerInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (event.getClickedBlock() == null) return;

        Player player = event.getPlayer();
        if (!mineManager.isMineItem(player.getInventory().getItemInMainHand())) return;

        // Permission check
        if (!player.hasPermission("minus.use")) {
            player.sendMessage("§c[Мина] §7У вас нет прав для установки мин!");
            return;
        }

        event.setCancelled(true);

        // Place mine one block above the clicked block
        Location placeLoc = event.getClickedBlock().getRelative(BlockFace.UP).getLocation();
        mineManager.placeMine(player, placeLoc);

        // Consume one item
        var mainHand = player.getInventory().getItemInMainHand();
        mainHand.setAmount(mainHand.getAmount() - 1);

        player.sendMessage("§c[Мина] §7Мина установлена! §8(невидима для других игроков)");
    }

    /**
     * Detects when a player steps on a mine.
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();

        // Only check if the player actually changed block position
        Location from = event.getFrom();
        Location to = event.getTo();
        if (to == null) return;
        if (from.getBlockX() == to.getBlockX()
                && from.getBlockY() == to.getBlockY()
                && from.getBlockZ() == to.getBlockZ()) return;

        // Check for nearby mines
        double radius = mineManager.getTriggerRadius();
        for (Entity entity : player.getNearbyEntities(radius, radius, radius)) {
            if (entity instanceof ArmorStand stand) {
                if (mineManager.isMine(stand) && !mineManager.isOwner(stand, player)) {
                    mineManager.triggerMine(stand, player);
                    break;
                }
            }
        }
    }
}
