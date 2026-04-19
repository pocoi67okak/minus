package com.minus;

import org.bukkit.plugin.java.JavaPlugin;

public class MinusPlugin extends JavaPlugin {

    private MineManager mineManager;
    private SaperkaTask saperkaTask;

    @Override
    public void onEnable() {
        mineManager = new MineManager(this);

        getServer().getPluginManager().registerEvents(new MineListener(this, mineManager), this);

        var cmd = getCommand("minus");
        var executor = new MinusCommand(this, mineManager);
        cmd.setExecutor(executor);
        cmd.setTabCompleter(executor);

        // Start saperka (mine detector) scanning task — runs every 5 ticks
        saperkaTask = new SaperkaTask(this, mineManager);
        saperkaTask.runTaskTimer(this, 20L, 5L);

        getLogger().info("Minus plugin enabled!");
    }

    @Override
    public void onDisable() {
        if (saperkaTask != null) {
            saperkaTask.cancel();
        }
        getLogger().info("Minus plugin disabled!");
    }

    public MineManager getMineManager() {
        return mineManager;
    }
}
