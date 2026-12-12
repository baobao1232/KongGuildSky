package king.kongguilds;

import king.kongguilds.Command.GuildCommands;
import king.kongguilds.Config.GuildConfig;
import king.kongguilds.License.LicenseManager;
import king.kongguilds.Listener.GuildListener;
import king.kongguilds.Manager.GuildManager;
import king.kongguilds.Manager.MessageManager;
import king.kongguilds.Model.Guild;
import king.kongguilds.TaskManager.TaskManager;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Method;

public class Main extends JavaPlugin {
    private static Main instance;
    private GuildManager guildManager;
    private MessageManager messageManager;


    @Override
    public void onEnable() {
        instance = this;

        //        LicenseManager licenseManager = new LicenseManager(this);
//        if (!licenseManager.isLicenseValid()) {
//            getLogger().severe("❌ Plugin sẽ bị vô hiệu hóa do license không hợp lệ.");
//            getServer().getPluginManager().disablePlugin(this);
//            return;
//        }
//
//        getLogger().info("✅ License OK. Đang bật plugin...");


        migrateLegacy();
        createPluginFolder();
        loadPluginConfig();
        if (!loadMessages()) return;


        guildManager = new GuildManager(this, messageManager);

        // ✅ ĐĂNG KÝ NGAY


        // async load dữ liệu thì để async
        guildManager.asyncLoadGuilds(() -> {
            registerCommands();
            registerListeners();
            startTasks();
            getLogger().info("KongGuilds đã bật thành công!");
        });
    }

    @Override
    public void onDisable() {
        if (guildManager != null) {
            for (Guild guild : guildManager.getAllGuilds()) {
                guildManager.saveGuildSync(guild.getName());
            }
        }
        instance = null;
        getLogger().info("KongGuilds đã tắt.");
    }

    private void migrateLegacy(){
        java.nio.file.Path old=getDataFolder().toPath().resolveSibling("KongGuilds"),dst=getDataFolder().toPath();
        if(!java.nio.file.Files.isDirectory(old)||java.nio.file.Files.exists(dst.resolve("Guilds")))return;
        try(var files=java.nio.file.Files.walk(old)){
            for(var source:files.toList()){
                var relative=old.relativize(source);
                if(relative.getNameCount()>0&&(relative.startsWith("Guilds")||relative.toString().equals("config.yml")||relative.toString().equals("messages.yml"))){
                    var target=dst.resolve(relative);
                    if(java.nio.file.Files.isDirectory(source))java.nio.file.Files.createDirectories(target);
                    else if(!java.nio.file.Files.exists(target)){java.nio.file.Files.createDirectories(target.getParent());java.nio.file.Files.copy(source,target);}
                }
            }
        }catch(java.io.IOException ex){throw new IllegalStateException("Không thể chuyển dữ liệu Guild cũ",ex);}
    }
    private void createPluginFolder() {
        getDataFolder().mkdirs();
        saveDefaultConfig();
    }

    private void loadPluginConfig() {
        GuildConfig.load(this);
    }

    private boolean loadMessages() {
        messageManager = new MessageManager();
        try {
            messageManager.load(new File(getDataFolder(), "messages.yml"));
            return true;
        } catch (IOException e) {
            getLogger().severe("Không thể load messages.yml! Plugin sẽ bị vô hiệu.");
            e.printStackTrace();
            getServer().getPluginManager().disablePlugin(this);
            return false;
        }
    }

    private void registerCommands() {
        getCommand("guilds").setExecutor(new GuildCommands(this, guildManager, messageManager));
    }

    private void registerListeners() {
        getServer().getPluginManager().registerEvents(new GuildListener(this, guildManager, messageManager), this);
    }

    private void startTasks() {
        TaskManager.startInviteCleanupTask(this, guildManager); // ✅ gọn gàng, đồng bộ
    }

    public static Main getInstance() {
        return instance;
    }

    public GuildManager getGuildManager() {
        return this.guildManager;
    }


}
