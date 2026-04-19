package com.minus;

import org.bukkit.*;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

public class MineManager {

    private final MinusPlugin plugin;

    // PDC keys
    private final NamespacedKey mineKey;
    private final NamespacedKey mineOwnerKey;
    private final NamespacedKey mineItemKey;
    private final NamespacedKey saperkaItemKey;
    private final NamespacedKey saperkaUsesKey;

    // Settings
    private static final double TRIGGER_RADIUS = 0.8;
    private static final double SAPERKA_RANGE = 15.0;
    private static final int SAPERKA_MAX_USES = 5;
    private static final float EXPLOSION_POWER = 4.0f;         // TNT-level block destruction
    private static final double EXTRA_DAMAGE_MAX = 16.0;        // Extra damage at point-blank (8 hearts)
    private static final double EXTRA_DAMAGE_RADIUS = 6.0;      // Crystal-like damage radius

    public MineManager(MinusPlugin plugin) {
        this.plugin = plugin;
        this.mineKey = new NamespacedKey(plugin, "minus_mine");
        this.mineOwnerKey = new NamespacedKey(plugin, "minus_owner");
        this.mineItemKey = new NamespacedKey(plugin, "minus_mine_item");
        this.saperkaItemKey = new NamespacedKey(plugin, "minus_saperka");
        this.saperkaUsesKey = new NamespacedKey(plugin, "minus_saperka_uses");
    }

    // ─── Item Creation ──────────────────────────────────────

    /**
     * Creates the mine item that players place on the ground.
     */
    public ItemStack createMineItem(int amount) {
        ItemStack item = new ItemStack(Material.GUNPOWDER, amount);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName("§c§lМина");
        meta.setLore(Arrays.asList(
                "",
                "§7Установите на землю,",
                "§7чтобы взорвать врага!",
                "",
                "§4❖ §cУрон как от кристалла",
                "§4❖ §cРазрушение блоков как от ТНТ",
                "",
                "§8ПКМ по блоку — установить"
        ));
        meta.getPersistentDataContainer().set(mineItemKey, PersistentDataType.BOOLEAN, true);
        item.setItemMeta(meta);
        return item;
    }

    /**
     * Creates the Saperka (mine detector) item with 5 uses.
     */
    public ItemStack createSaperkaItem() {
        ItemStack item = new ItemStack(Material.GOLDEN_SHOVEL, 1);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName("§e§lСапёрка");
        meta.setLore(buildSaperkaLore(SAPERKA_MAX_USES));
        meta.setUnbreakable(true);
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        pdc.set(saperkaItemKey, PersistentDataType.BOOLEAN, true);
        pdc.set(saperkaUsesKey, PersistentDataType.INTEGER, SAPERKA_MAX_USES);
        item.setItemMeta(meta);
        return item;
    }

    /**
     * Builds the lore for the Saperka showing remaining uses.
     */
    private List<String> buildSaperkaLore(int usesLeft) {
        String bar = "§a";
        for (int i = 0; i < SAPERKA_MAX_USES; i++) {
            if (i == usesLeft) bar += "§c";
            bar += "■";
        }
        return Arrays.asList(
                "",
                "§7Металлоискатель для мин",
                "",
                "§e❖ §7Держите в руке для поиска",
                "§e❖ §7ПКМ по блоку — обезвредить мину",
                "§e❖ §7Обнаруживает мины в радиусе §e15 §7блоков",
                "§e❖ §cНе обнаруживает капканы",
                "",
                "§7Прочность: " + bar + " §8(" + usesLeft + "/" + SAPERKA_MAX_USES + ")",
                "§c⚠ §7Промах = -1 прочность!"
        );
    }

    /**
     * Returns remaining uses of a Saperka item.
     */
    public int getSaperkaUses(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return 0;
        Integer uses = item.getItemMeta().getPersistentDataContainer()
                .get(saperkaUsesKey, PersistentDataType.INTEGER);
        return uses != null ? uses : 0;
    }

    /**
     * Damages the Saperka by 1 use. Returns remaining uses.
     * If uses reach 0, the item should be destroyed by the caller.
     */
    public int damageSaperka(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return 0;
        ItemMeta meta = item.getItemMeta();
        int uses = getSaperkaUses(item);
        int remaining = Math.max(0, uses - 1);
        meta.getPersistentDataContainer().set(saperkaUsesKey, PersistentDataType.INTEGER, remaining);
        meta.setLore(buildSaperkaLore(remaining));
        item.setItemMeta(meta);
        return remaining;
    }

    // ─── Item Checks ────────────────────────────────────────

    public boolean isMineItem(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        return item.getItemMeta().getPersistentDataContainer()
                .has(mineItemKey, PersistentDataType.BOOLEAN);
    }

    public boolean isSaperkaItem(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        return item.getItemMeta().getPersistentDataContainer()
                .has(saperkaItemKey, PersistentDataType.BOOLEAN);
    }

    // ─── Mine Placement ─────────────────────────────────────

    /**
     * Places an invisible mine (ArmorStand marker) at the location.
     */
    public ArmorStand placeMine(Player owner, Location location) {
        Location mineLoc = location.getBlock().getLocation().add(0.5, 0, 0.5);

        ArmorStand stand = location.getWorld().spawn(mineLoc, ArmorStand.class, as -> {
            as.setVisible(false);
            as.setGravity(false);
            as.setMarker(true);
            as.setInvulnerable(true);
            as.setSmall(true);
            as.setCustomNameVisible(false);
            as.setSilent(true);
            as.setCanPickupItems(false);

            PersistentDataContainer pdc = as.getPersistentDataContainer();
            pdc.set(mineKey, PersistentDataType.BOOLEAN, true);
            pdc.set(mineOwnerKey, PersistentDataType.STRING, owner.getUniqueId().toString());
        });

        // Feedback only for the owner
        owner.spawnParticle(Particle.SMOKE, mineLoc.clone().add(0, 0.2, 0), 8, 0.2, 0.05, 0.2, 0.01);
        owner.playSound(mineLoc, Sound.BLOCK_STONE_PLACE, 0.8f, 0.5f);

        return stand;
    }

    // ─── Mine Detection ─────────────────────────────────────

    public boolean isMine(ArmorStand stand) {
        return stand.getPersistentDataContainer().has(mineKey, PersistentDataType.BOOLEAN);
    }

    public boolean isOwner(ArmorStand stand, Player player) {
        String ownerUuid = stand.getPersistentDataContainer()
                .get(mineOwnerKey, PersistentDataType.STRING);
        return ownerUuid != null && ownerUuid.equals(player.getUniqueId().toString());
    }

    // ─── Mine Trigger ───────────────────────────────────────

    /**
     * Triggers a mine: TNT-level explosion + crystal-level bonus damage.
     */
    public void triggerMine(ArmorStand mine, Player victim) {
        Location loc = mine.getLocation();
        World world = loc.getWorld();

        // Grab owner UUID before removing
        String ownerUuid = mine.getPersistentDataContainer()
                .get(mineOwnerKey, PersistentDataType.STRING);

        // Remove the mine entity
        mine.remove();

        // TNT-level explosion — breaks blocks, deals base damage
        world.createExplosion(loc, EXPLOSION_POWER, false, true);

        // Additional crystal-level damage to nearby players
        for (Entity entity : world.getNearbyEntities(loc, EXTRA_DAMAGE_RADIUS, EXTRA_DAMAGE_RADIUS, EXTRA_DAMAGE_RADIUS)) {
            if (entity instanceof Player p && !entity.isDead()) {
                double distance = p.getLocation().distance(loc);
                if (distance < EXTRA_DAMAGE_RADIUS) {
                    double extraDamage = EXTRA_DAMAGE_MAX * (1.0 - distance / EXTRA_DAMAGE_RADIUS);
                    p.damage(extraDamage);
                }
            }
        }

        // Notify owner
        if (ownerUuid != null) {
            try {
                Player owner = Bukkit.getPlayer(UUID.fromString(ownerUuid));
                if (owner != null && owner.isOnline()) {
                    owner.sendMessage("§c[Мина] §aНа вашу мину наступил: §e" + victim.getName() + "§a!");
                    owner.playSound(owner.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1.0f);
                }
            } catch (IllegalArgumentException ignored) {
            }
        }
    }

    // ─── Saperka (Mine Detector) ────────────────────────────

    /**
     * Finds a mine ArmorStand at the exact block location (for defusing).
     * Checks the block above the given location (where mines are placed).
     */
    public ArmorStand findMineAtBlock(Location blockAbove) {
        Location center = blockAbove.getBlock().getLocation().add(0.5, 0, 0.5);
        for (Entity entity : center.getWorld().getNearbyEntities(center, 0.6, 0.6, 0.6)) {
            if (entity instanceof ArmorStand stand && isMine(stand)) {
                return stand;
            }
        }
        return null;
    }

    /**
     * Finds the nearest mine ArmorStand within radius of the given location.
     * Used by the SaperkaTask for mine detection.
     */
    public ArmorStand findNearestMine(Location loc, double radius) {
        ArmorStand nearest = null;
        double nearestDist = Double.MAX_VALUE;

        for (Entity entity : loc.getWorld().getNearbyEntities(loc, radius, radius, radius)) {
            if (entity instanceof ArmorStand stand && isMine(stand)) {
                double dist = stand.getLocation().distance(loc);
                if (dist < nearestDist) {
                    nearestDist = dist;
                    nearest = stand;
                }
            }
        }

        return nearest;
    }

    // ─── Admin Utilities ────────────────────────────────────

    /**
     * Removes all mine ArmorStands within a radius.
     */
    public int clearMines(Location center, double radius) {
        int count = 0;
        for (ArmorStand stand : center.getWorld().getEntitiesByClass(ArmorStand.class)) {
            if (isMine(stand) && stand.getLocation().distance(center) <= radius) {
                stand.remove();
                count++;
            }
        }
        return count;
    }

    // ─── Getters ────────────────────────────────────────────

    public double getTriggerRadius() {
        return TRIGGER_RADIUS;
    }

    public double getSaperkaRange() {
        return SAPERKA_RANGE;
    }
}
