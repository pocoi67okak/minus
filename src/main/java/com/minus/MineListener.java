package com.minus;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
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
        var itemInHand = player.getInventory().getItemInMainHand();

        // Saperka defuse: right-click exact block to remove mine on it
        if (mineManager.isSaperkaItem(itemInHand)) {
            event.setCancelled(true);
            handleDefuse(player, event.getClickedBlock().getRelative(BlockFace.UP).getLocation());
            return;
        }

        // Mine placement
        if (!mineManager.isMineItem(itemInHand)) return;

        if (!player.hasPermission("minus.use")) {
            player.sendMessage("§c[Мина] §7У вас нет прав для установки мин!");
            return;
        }

        event.setCancelled(true);

        Location placeLoc = event.getClickedBlock().getRelative(BlockFace.UP).getLocation();
        mineManager.placeMine(player, placeLoc);

        var mainHand = player.getInventory().getItemInMainHand();
        mainHand.setAmount(mainHand.getAmount() - 1);

        player.sendMessage("§c[Мина] §7Мина установлена! §8(невидима для других игроков)");
    }

    /**
     * Attempts to defuse a mine at the exact clicked block.
     * If the block has a mine — mine is removed.
     * If no mine — saperka loses 1 durability. At 0 it breaks.
     */
    private void handleDefuse(Player player, Location blockAbove) {
        var saperka = player.getInventory().getItemInMainHand();
        ArmorStand mine = mineManager.findMineAtBlock(blockAbove);

        if (mine != null) {
            // Success — mine found and defused
            Location mineLoc = mine.getLocation();
            mine.remove();

            player.sendMessage("§e[Сапёрка] §aМина обезврежена!");
            player.playSound(mineLoc, Sound.BLOCK_ANVIL_USE, 0.6f, 1.5f);
            player.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, mineLoc.add(0, 0.5, 0), 15, 0.3, 0.3, 0.3);
        } else {
            // Miss — damage saperka
            int remaining = mineManager.damageSaperka(saperka);

            if (remaining <= 0) {
                // Saperka broke
                player.getInventory().setItemInMainHand(null);
                player.playSound(player.getLocation(), Sound.ENTITY_ITEM_BREAK, 1.0f, 1.0f);
                player.sendMessage("§c[Сапёрка] §7Промах! Сапёрка §4сломалась§7!");
            } else {
                player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.7f, 0.5f);
                player.sendMessage("§e[Сапёрка] §7Промах! Осталось прочности: §c" + remaining + "§7/§e5");
            }
        }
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
