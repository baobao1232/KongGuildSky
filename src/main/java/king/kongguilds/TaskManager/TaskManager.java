package king.kongguilds.TaskManager;

import king.kongguilds.Manager.GuildManager;
import king.kongguilds.Model.Guild;
import king.kongguilds.Model.TimedInvite;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Iterator;
import java.util.Map;
import java.util.UUID;


public class TaskManager {
    public static void startInviteCleanupTask(JavaPlugin plugin, GuildManager guildManager) {
        //Bukkit.getLogger().info("Clean task ddax call");
        plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
            Iterator<Map.Entry<UUID, TimedInvite>> iterator = guildManager.getPendingInvites().entrySet().iterator();
            while (iterator.hasNext()) {
                if (iterator.next().getValue().isExpired()) {
                    iterator.remove();
                }
            }
        }, 20L * 30, 20L * 30);
    }

    public static void startGuildTagTask(JavaPlugin plugin) {
        Bukkit.getScheduler().runTaskTimer(plugin, GuildManager::tickAll, 1L, 1L);
    }
}
