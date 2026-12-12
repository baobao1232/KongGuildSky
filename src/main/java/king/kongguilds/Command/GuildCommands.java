package king.kongguilds.Command;

import king.kongguilds.Gui.GuildGUI;
import king.kongguilds.Manager.GuildManager;
import king.kongguilds.Manager.MessageManager;
import king.kongguilds.Model.Guild;
import king.kongguilds.Model.Member;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.*;

public class GuildCommands implements CommandExecutor, org.bukkit.command.TabCompleter {

    private final GuildManager guildManager;
    private final MessageManager messageManager;
    private final JavaPlugin plugin;

    public GuildCommands(JavaPlugin plugin, GuildManager guildManager, MessageManager messageManager) {
        this.plugin = plugin;
        this.guildManager = guildManager;
        this.messageManager = messageManager;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {

        if (!(sender instanceof Player player)) {
            sender.sendMessage(messageManager.getMessage("member", "only_players"));
            return true;
        }

        Guild guild = guildManager.getPlayerGuild(player);
        boolean isAdmin = player.hasPermission("guild.admin");

        if (args.length == 0) {
            if(guild!=null)GuildGUI.openGuildInfoGUI(player,guild,0);else player.sendMessage("§e/g create <tên> | /g accept");
            return true;
        }

        /* =========================
           MEMBER COMMANDS
           ========================= */
        switch (args[0].toLowerCase()) {
            case "create":
                if(args.length!=2){player.sendMessage("§c/g create <tên>");return true;}
                switch (guildManager.createGuild(player, args[1])) {
                    case SUCCESS -> {}
                    case ALREADY_IN_GUILD -> player.sendMessage("§cBạn đã có guild.");
                    case NAME_EXISTS -> player.sendMessage("§cTên guild đã tồn tại.");
                    case INVALID_NAME -> player.sendMessage("§cTên guild không hợp lệ.");
                }
                return true;

            case "leave":
                guildManager.leaveGuild(player);
                return true;

            case "disband":
                if(args.length!=2||!args[1].equalsIgnoreCase("confirm")){player.sendMessage("§cDùng /g disband confirm để giải tán vĩnh viễn.");return true;}
                guildManager.disbandGuild(player);
                return true;


            case "info":
                if (guild == null) {
                    player.sendMessage(messageManager.getMessage("member", "not_in_guild"));
                    return true;
                }
                GuildGUI.openGuildInfoGUI(player, guild, 0);
                return true;
            case "invite":
                if (guild == null) {
                    player.sendMessage(messageManager.getMessage("member", "not_in_guild"));
                    return true;
                }

                if (args.length < 2) {
                    player.sendMessage("§cSử dụng: /g invite <player>");
                    return true;
                }

                Member inviter = guild.getMembers().get(player.getUniqueId());
                if (inviter == null) return true;

                if (Guild.RankType.parse(inviter.getRank()).getLevel()<2) {
                    player.sendMessage("§cBạn không có quyền mời.");
                    return true;
                }

                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    player.sendMessage(messageManager.getMessage("member", "player_not_found"));
                    return true;
                }

                if (guildManager.getPlayerGuild(target) != null) {
                    player.sendMessage("§cNgười chơi này đã có guild.");
                    return true;
                }

                guildManager.inviteMember(target.getUniqueId(), guild.getName());

                player.sendMessage("§aĐã mời " + target.getName() + " vào guild.");
                target.sendMessage("§eBạn được mời vào guild §a" + guild.getName()
                        + "§e. Dùng §a/g accept §ehoặc §c/g reject");

                return true;

            case "donate":
                if (guild == null) {
                    player.sendMessage("§cBạn chưa tham gia guild nào.");
                    return true;
                }

                GuildGUI.openDonateGUI(player, guild);
                return true;

            case "storage":
                if (guild == null) {
                    player.sendMessage(messageManager.getMessage("member", "not_in_guild"));
                    return true;
                }

                GuildGUI.openStorageGUI(player, guild);
                player.sendMessage(messageManager.getMessage("member", "storage_opened"));
                return true;

            case "accept":
                guildManager.acceptInvite(player);

                return true;

            case "reject":
                guildManager.rejectInvite(player.getUniqueId());
                player.sendMessage(messageManager.getMessage("member", "reject_success"));
                return true;

            case "chat":
                if (guild == null) {
                    player.sendMessage("§cBạn không thuộc guild nào.");
                    return true;
                }

                if (args.length == 1) {
                    guildManager.toggleGuildChat(player);
                    return true;
                }

                String message = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
                guildManager.sendGuildMessage(plugin, guild, player, message);
                return true;
        }

        /* =========================
           ADMIN COMMANDS
           ========================= */
        if (args[0].equalsIgnoreCase("admin")) {

            if (!isAdmin) {
                player.sendMessage(messageManager.getMessage("admin", "no_permission"));
                return true;
            }

            if (args.length < 2) {
                player.sendMessage("§c/guild admin <disband|add|kick|addexp|addlevel|reload>");
                return true;
            }

            switch (args[1].toLowerCase()) {

                case "reload":
                    try {
                        plugin.reloadConfig();king.kongguilds.Config.GuildConfig.load(plugin);
                        player.sendMessage("§aĐã tải lại cấu hình.");
                        messageManager.load(new File(plugin.getDataFolder(), "messages.yml"));
                    } catch (IOException e) {
                        player.sendMessage("§cReload thất bại.");
                        e.printStackTrace();
                    }
                    return true;

                case "addexp":
                    if (args.length < 4) return true;
                    Guild gExp = guildManager.getGuild(args[2]);
                    if (gExp == null) return true;

                    int exp;try{exp=Integer.parseInt(args[3]);if(exp<=0)throw new NumberFormatException();}catch(NumberFormatException ex){player.sendMessage("§cSố EXP không hợp lệ.");return true;}
                    gExp.addExp(exp);guildManager.saveGuildSync(gExp.getName());
                    player.sendMessage("§aĐã cộng " + exp + " exp cho guild.");
                    return true;

                case "addlevel":
                    if (args.length < 4) return true;
                    Guild gLvl = guildManager.getGuild(args[2]);
                    if (gLvl == null) return true;

                    int lvl;try{lvl=Integer.parseInt(args[3]);if(lvl<=0)throw new NumberFormatException();}catch(NumberFormatException ex){player.sendMessage("§cSố level không hợp lệ.");return true;}
                    gLvl.addLevel(lvl);guildManager.saveGuildSync(gLvl.getName());
                    player.sendMessage("§aĐã cộng " + lvl + " level cho guild.");
                    return true;
            }
        }

        player.sendMessage(messageManager.getMessage("member", "usage"));
        return true;
    }
    @Override public List<String> onTabComplete(CommandSender s,Command c,String a,String[] args){
        List<String> options=new ArrayList<>();
        if(args.length==1){options.addAll(List.of("create","info","invite","accept","reject","leave","disband","donate","storage","chat"));if(s.hasPermission("guild.admin"))options.add("admin");}
        if(args.length==2&&args[0].equalsIgnoreCase("invite"))for(Player p:Bukkit.getOnlinePlayers())options.add(p.getName());
        if(args.length==2&&args[0].equalsIgnoreCase("disband"))options.add("confirm");
        if(args.length==2&&args[0].equalsIgnoreCase("admin")&&s.hasPermission("guild.admin"))options.addAll(List.of("reload","addexp","addlevel"));
        String prefix=args[args.length-1].toLowerCase(Locale.ROOT);return options.stream().filter(v->v.toLowerCase(Locale.ROOT).startsWith(prefix)).toList();
    }
}
