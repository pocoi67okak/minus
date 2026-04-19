package com.minus;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class MinusCommand implements CommandExecutor, TabCompleter {

    private final MinusPlugin plugin;
    private final MineManager mineManager;

    public MinusCommand(MinusPlugin plugin, MineManager mineManager) {
        this.plugin = plugin;
        this.mineManager = mineManager;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "give" -> handleGive(sender, args);
            case "saperka" -> handleSaperka(sender, args);
            case "clear" -> handleClear(sender, args);
            default -> sendHelp(sender);
        }

        return true;
    }

    // ─── /minus give <player> [amount] ──────────────────────

    private void handleGive(CommandSender sender, String[] args) {
        if (!sender.hasPermission("minus.admin")) {
            sender.sendMessage("§c[Мина] §7Недостаточно прав!");
            return;
        }

        if (args.length < 2) {
            sender.sendMessage("§c[Мина] §7Использование: §e/minus give <игрок> [кол-во]");
            return;
        }

        Player target = Bukkit.getPlayer(args[1]);
        if (target == null) {
            sender.sendMessage("§c[Мина] §7Игрок §e" + args[1] + " §7не найден или оффлайн!");
            return;
        }

        int amount = 1;
        if (args.length >= 3) {
            try {
                amount = Integer.parseInt(args[2]);
                if (amount < 1 || amount > 64) {
                    sender.sendMessage("§c[Мина] §7Количество должно быть от 1 до 64!");
                    return;
                }
            } catch (NumberFormatException e) {
                sender.sendMessage("§c[Мина] §7Неверное количество: §e" + args[2]);
                return;
            }
        }

        ItemStack mineItem = mineManager.createMineItem(amount);
        target.getInventory().addItem(mineItem);

        sender.sendMessage("§c[Мина] §7Выдано §e" + amount + " §7мин(а) игроку §a" + target.getName());
        target.sendMessage("§c[Мина] §7Вы получили §e" + amount + " §7мин(а)!");
    }

    // ─── /minus saperka <player> ────────────────────────────

    private void handleSaperka(CommandSender sender, String[] args) {
        if (!sender.hasPermission("minus.admin")) {
            sender.sendMessage("§c[Мина] §7Недостаточно прав!");
            return;
        }

        if (args.length < 2) {
            sender.sendMessage("§c[Мина] §7Использование: §e/minus saperka <игрок>");
            return;
        }

        Player target = Bukkit.getPlayer(args[1]);
        if (target == null) {
            sender.sendMessage("§c[Мина] §7Игрок §e" + args[1] + " §7не найден или оффлайн!");
            return;
        }

        ItemStack saperka = mineManager.createSaperkaItem();
        target.getInventory().addItem(saperka);

        sender.sendMessage("§c[Мина] §7Выдана §eСапёрка §7игроку §a" + target.getName());
        target.sendMessage("§e[Сапёрка] §7Вы получили §eСапёрку§7! Держите в руке для поиска мин.");
    }

    // ─── /minus clear [radius] ──────────────────────────────

    private void handleClear(CommandSender sender, String[] args) {
        if (!sender.hasPermission("minus.admin")) {
            sender.sendMessage("§c[Мина] §7Недостаточно прав!");
            return;
        }

        if (!(sender instanceof Player player)) {
            sender.sendMessage("§c[Мина] §7Эта команда доступна только игрокам!");
            return;
        }

        double radius = 50;
        if (args.length >= 2) {
            try {
                radius = Double.parseDouble(args[1]);
                if (radius <= 0 || radius > 500) {
                    sender.sendMessage("§c[Мина] §7Радиус должен быть от 1 до 500!");
                    return;
                }
            } catch (NumberFormatException e) {
                sender.sendMessage("§c[Мина] §7Неверный радиус: §e" + args[1]);
                return;
            }
        }

        int removed = mineManager.clearMines(player.getLocation(), radius);
        sender.sendMessage("§c[Мина] §7Удалено §e" + removed + " §7мин(а) в радиусе §e" + (int) radius + " §7блоков.");
    }

    // ─── Help ───────────────────────────────────────────────

    private void sendHelp(CommandSender sender) {
        sender.sendMessage("");
        sender.sendMessage("§c§l  💣 Minus §8— §7Команды");
        sender.sendMessage("§8  ─────────────────────────");
        sender.sendMessage("§e  /minus give <игрок> [кол-во] §8— §7Выдать мины");
        sender.sendMessage("§e  /minus saperka <игрок> §8— §7Выдать сапёрку");
        sender.sendMessage("§e  /minus clear [радиус] §8— §7Удалить мины");
        sender.sendMessage("");
    }

    // ─── Tab Complete ───────────────────────────────────────

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> completions = new ArrayList<>();

        if (args.length == 1) {
            completions.addAll(Arrays.asList("give", "saperka", "clear"));
        } else if (args.length == 2) {
            if (args[0].equalsIgnoreCase("give") || args[0].equalsIgnoreCase("saperka")) {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    completions.add(player.getName());
                }
            }
        }

        String lastArg = args[args.length - 1].toLowerCase();
        completions.removeIf(s -> !s.toLowerCase().startsWith(lastArg));

        return completions;
    }
}
