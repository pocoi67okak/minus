package com.minus;

import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

/**
 * Periodically scans for mines near players holding the Saperka item.
 * Acts like a metal detector — beeps faster and louder as the player
 * gets closer to a mine.
 */
public class SaperkaTask extends BukkitRunnable {

    private final MinusPlugin plugin;
    private final MineManager mineManager;
    private int tick = 0;

    public SaperkaTask(MinusPlugin plugin, MineManager mineManager) {
        this.plugin = plugin;
        this.mineManager = mineManager;
    }

    @Override
    public void run() {
        tick++;

        for (Player player : Bukkit.getOnlinePlayers()) {
            // Check both hands for saperka
            boolean holding = mineManager.isSaperkaItem(player.getInventory().getItemInMainHand())
                    || mineManager.isSaperkaItem(player.getInventory().getItemInOffHand());

            if (!holding) continue;

            ArmorStand nearest = mineManager.findNearestMine(
                    player.getLocation(), mineManager.getSaperkaRange()
            );

            if (nearest == null) {
                // No mines nearby — show clear status periodically
                if (tick % 20 == 0) {
                    player.spigot().sendMessage(ChatMessageType.ACTION_BAR,
                            new TextComponent("§e⚡ Сапёрка §8| §7[§8■■■■■§7] §8Нет сигнала"));
                }
                continue;
            }

            double distance = nearest.getLocation().distance(player.getLocation());

            // Signal strength tiers
            String signal;
            float pitch;
            int beepInterval; // how often to beep (in task ticks, 1 tick = 5 game ticks = 0.25s)

            if (distance <= 2.0) {
                signal = "§7[§c■■■■■§7] §4§lМИНА ПОД ВАМИ!";
                pitch = 2.0f;
                beepInterval = 1;
            } else if (distance <= 4.0) {
                signal = "§7[§6■■■■§8■§7] §cМина рядом!";
                pitch = 1.7f;
                beepInterval = 2;
            } else if (distance <= 7.0) {
                signal = "§7[§e■■■§8■■§7] §6Сигнал усиливается...";
                pitch = 1.3f;
                beepInterval = 4;
            } else if (distance <= 11.0) {
                signal = "§7[§e■■§8■■■§7] §eСигнал...";
                pitch = 1.0f;
                beepInterval = 6;
            } else {
                signal = "§7[§e■§8■■■■§7] §7Слабый сигнал";
                pitch = 0.7f;
                beepInterval = 8;
            }

            // Action bar display
            player.spigot().sendMessage(ChatMessageType.ACTION_BAR,
                    new TextComponent("§e⚡ Сапёрка §8| " + signal + " §8| §7" +
                            String.format("%.1f", distance) + "м"));

            // Beep based on distance (closer = more frequent)
            if (tick % beepInterval == 0) {
                player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 0.6f, pitch);
            }

            // Directional particles when close — guide player toward the mine
            if (distance <= 5.0 && tick % 2 == 0) {
                Location pLoc = player.getLocation().add(0, 1.0, 0);
                Location mLoc = nearest.getLocation();

                double dx = mLoc.getX() - pLoc.getX();
                double dy = mLoc.getY() - pLoc.getY();
                double dz = mLoc.getZ() - pLoc.getZ();
                double len = Math.sqrt(dx * dx + dy * dy + dz * dz);

                if (len > 0.1) {
                    for (int i = 1; i <= 3; i++) {
                        double t = i * 0.4;
                        Location particleLoc = pLoc.clone().add(
                                dx / len * t, dy / len * t, dz / len * t
                        );
                        player.spawnParticle(Particle.CRIT, particleLoc, 1, 0, 0, 0, 0);
                    }
                }
            }

            // Red dust warning at very close range
            if (distance <= 2.0 && tick % 4 == 0) {
                Location mineLoc = nearest.getLocation().add(0, 0.3, 0);
                player.spawnParticle(Particle.DUST,
                        mineLoc, 5, 0.3, 0.1, 0.3,
                        new Particle.DustOptions(org.bukkit.Color.RED, 1.0f));
            }
        }
    }
}
