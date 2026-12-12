package king.kongguilds.Listener;

import king.kongguilds.Gui.GUIHolder;
import king.kongguilds.Gui.GUIType;
import king.kongguilds.Gui.GuildGUI;
import king.kongguilds.Gui.GuildMemberEditGUI;
import king.kongguilds.Manager.GuildManager;
import king.kongguilds.Manager.GuildPermissions.Action;
import king.kongguilds.Manager.ItemValueCalculator;
import king.kongguilds.Manager.MessageManager;
import king.kongguilds.Model.Guild;
import king.kongguilds.Model.Member;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.*;

public class GuildListener implements Listener {

    private final GuildManager guildManager;
    private final MessageManager messageManager;
    private final JavaPlugin plugin;

    public GuildListener(JavaPlugin plugin, GuildManager guildManager, MessageManager messageManager) {
        this.plugin = plugin;
        this.guildManager = guildManager;
        this.messageManager = messageManager;
    }

    /* =========================
       DONATE SLOT CHECK
       ========================= */
    private boolean isDonateSlot(int slot) {
        if (slot == 29) return false;
        return (slot >= 0 && slot <= 6)
                || (slot >= 9 && slot <= 15)
                || (slot >= 18 && slot <= 24)
                || (slot >= 27 && slot <= 33);
    }

    /* =========================
       GUILD INFO GUI
       ========================= */
    @EventHandler
    public void onGuildInfoClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (!(event.getInventory().getHolder() instanceof GUIHolder holder)) return;
        if (holder.getType() != GUIType.GUILD_INFO) return;

        event.setCancelled(true);

        Guild guild = guildManager.getPlayerGuild(player);
        if (guild == null||!guild.getName().equals(holder.guildName())) return;

        int slot = event.getRawSlot();
        int page = holder.getPage();

        String memberKey=holder.key(slot);
        if(memberKey!=null){UUID id=UUID.fromString(memberKey);if(guildManager.permissions().outranks(guild,player.getUniqueId(),id)&&(guildManager.permissions().allows(guild,player.getUniqueId(),Action.EDIT_RANK)||guildManager.permissions().allows(guild,player.getUniqueId(),Action.KICK)))Bukkit.getScheduler().runTask(plugin,()->GuildMemberEditGUI.openEditGUI(player,guild,id));return;}
        if (slot == 8) {
            player.closeInventory();
            return;
        }

        if (slot == 26) {
            openStorage(player, guild);
            return;
        }

        if (slot == 30 && page > 0) {
            GuildGUI.openGuildInfoGUI(player, guild, page - 1);
            return;
        }

        if (slot == 32) {
            int perPage = 23;
            int maxPage = (int) Math.ceil((double) guild.getSortedMembers().size() / perPage);
            if (page + 1 < maxPage) {
                GuildGUI.openGuildInfoGUI(player, guild, page + 1);
            }
            return;
        }

        if (slot == 34) {
            if(guildManager.permissions().allows(guild,player.getUniqueId(),Action.DONATE))GuildGUI.openDonateGUI(player, guild);
        }

        if (slot == 35) {
            Member self = guild.getMembers().get(player.getUniqueId());
            if (self == null) return;

            if (!guildManager.permissions().allows(guild,player.getUniqueId(),Action.APPROVE)) {
                player.sendMessage("§cBạn không có quyền duyệt yêu cầu vật phẩm.");
                return;
            }

            GuildGUI.openApproveRequestGUI(player, guild, guildManager);
            return;
        }

    }

    /* =========================
       DONATE GUI CLICK
       ========================= */
    @EventHandler public void onDonateClick(InventoryClickEvent e){
        if(!(e.getInventory().getHolder() instanceof GUIHolder h)||h.getType()!=GUIType.DONATE)return;
        e.setCancelled(true);if(!(e.getWhoClicked() instanceof Player p))return;
        Guild g=guildManager.getPlayerGuild(p);if(g==null||!g.getName().equals(h.guildName()))return;
        if(!guildManager.permissions().allows(g,p.getUniqueId(),Action.DONATE))return;
        int raw=e.getRawSlot();if(raw<0)return;
        if(raw<e.getInventory().getSize()){
            if(raw==8)Bukkit.getScheduler().runTask(plugin,()->GuildGUI.openGuildInfoGUI(p,g,0));
            if(raw==26)Bukkit.getScheduler().runTask(plugin,()->GuildGUI.openStorageGUI(p,g));
            return;
        }
        if(e.getClickedInventory()!=p.getInventory()||!e.getClick().isLeftClick()||e.isShiftClick())return;
        ItemStack item=e.getCurrentItem();int points=ItemValueCalculator.points(item);if(points<=0){p.sendMessage("§cVật phẩm không có giá trị đóng góp.");return;}
        Inventory storage=g.getSharedStorageInventory();
        int room=0;for(ItemStack slot:storage.getContents()){if(slot==null||slot.getType().isAir())room+=item.getMaxStackSize();else if(slot.isSimilar(item))room+=Math.max(0,item.getMaxStackSize()-slot.getAmount());}
        if(room<item.getAmount()){p.sendMessage("§cKho guild đã đầy, vật phẩm giữ nguyên.");return;}
        ItemStack original=item.clone();e.setCurrentItem(null);storage.addItem(original);
        guildManager.updateMemberPoints(g.getName(),p.getUniqueId(),points);guildManager.addExpToGuild(p,points);
        p.sendMessage("§aĐã đóng góp +"+points+" điểm.");
    }
    @EventHandler public void onDrag(org.bukkit.event.inventory.InventoryDragEvent e){if(e.getInventory().getHolder() instanceof GUIHolder)e.setCancelled(true);}
    /* =========================
       STORAGE GUI CLOSE (FIX QUAN TRỌNG)
       ========================= */

    @EventHandler
    public void onClickStorageGui(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof GUIHolder holder)) return;
        if (holder.getType() != GUIType.STORAGE) return;

        e.setCancelled(true);

        Player player = (Player) e.getWhoClicked();
        Guild guild = guildManager.getPlayerGuild(player);
        if (guild == null||!guild.getName().equals(holder.guildName())) return;

        int rawSlot = e.getRawSlot();

        // ===== MENU =====
        if (rawSlot == 8) {
            GuildGUI.openGuildInfoGUI(player, guild, 0);
            return;
        }
        if (rawSlot == 7) {
            GuildGUI.openStorageGUI(player, guild);
            return;
        }
        if (rawSlot == 16) {
            player.closeInventory();
            return;
        }
        if (rawSlot == 34) {
            GuildGUI.openDonateGUI(player, guild);
            return;
        }

        // ===== CLICK ITEM TRONG STORAGE =====
        if (!isDonateSlot(rawSlot)||!guildManager.permissions().allows(guild,player.getUniqueId(),Action.REQUEST)) return;

        ItemStack clicked = guildManager.getItemFromStorageByKey(guild,holder.key(rawSlot));
        if (clicked == null || clicked.getType().isAir()) return;

        // 🔥 MỞ GUI XIN ITEM
        GuildGUI.openRequestItemGUI(player, guild, clicked);
    }

    @EventHandler public void onClickRequestGui(InventoryClickEvent e){
        if(!(e.getInventory().getHolder() instanceof GUIHolder h)||h.getType()!=GUIType.REQUEST_ITEM)return;
        e.setCancelled(true);Player p=(Player)e.getWhoClicked();Guild g=guildManager.getPlayerGuild(p);
        if(g==null||!g.getName().equals(h.guildName()))return;
        if(e.getRawSlot()==16){Bukkit.getScheduler().runTask(plugin,()->{p.closeInventory();});return;}
        if(e.getRawSlot()!=15||!guildManager.permissions().allows(g,p.getUniqueId(),Action.REQUEST))return;
        ItemStack item=guildManager.getItemFromStorageByKey(g,h.key(13));if(item==null){p.sendMessage("§cVật phẩm không còn trong kho.");return;}
        int cost=ItemValueCalculator.points(item);Member m=g.getMembers().get(p.getUniqueId());if(cost<=0||m.getScore()<cost){p.sendMessage("§cKhông đủ điểm.");return;}
        guildManager.requestItem(g.getName(),item,p.getUniqueId());p.sendMessage("§aĐã gửi yêu cầu. Điểm chỉ trừ khi duyệt.");
        Bukkit.getScheduler().runTask(plugin,()->{p.closeInventory();});
    }
    @EventHandler public void onClickApproveRequestGui(InventoryClickEvent e){
        if(!(e.getInventory().getHolder() instanceof GUIHolder h)||h.getType()!=GUIType.APPROVE_REQUEST)return;
        e.setCancelled(true);Player p=(Player)e.getWhoClicked();Guild g=guildManager.getPlayerGuild(p);
        if(g==null||!g.getName().equals(h.guildName()))return;
        if(!guildManager.permissions().allows(g,p.getUniqueId(),Action.APPROVE))return;
        String key=h.key(e.getRawSlot());if(key==null)return;
        ItemStack item=guildManager.getItemFromStorageByKey(g,key);if(item==null){p.sendMessage("§cVật phẩm không còn trong kho.");return;}
        guildManager.approveRequest(p,item);
        Bukkit.getScheduler().runTask(plugin,()->GuildGUI.openApproveRequestGUI(p,g,guildManager));
    }

    /* =========================
       GUILD CHAT
       ========================= */
    @EventHandler
    public void onGuildChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        if (!guildManager.isInGuildChatMode(player.getUniqueId())) return;

        event.setCancelled(true);String message=event.getMessage();Bukkit.getScheduler().runTask(plugin,()->{Guild g=guildManager.getPlayerGuild(player);if(g!=null)guildManager.sendGuildMessage(plugin,g,player,message);});
    }

    /* =========================
       STORAGE OPEN HELPER
       ========================= */
    private void openStorage(Player player, Guild guild) {
        GuildGUI.openStorageGUI(player, guild);
    }


    @EventHandler public void onMemberEdit(InventoryClickEvent e){
        if(!(e.getInventory().getHolder() instanceof GUIHolder h)||h.getType()!=GUIType.MEMBER_EDIT)return;
        e.setCancelled(true);Player p=(Player)e.getWhoClicked();Guild g=guildManager.getPlayerGuild(p);
        if(g==null||!g.getName().equals(h.guildName())||h.key(4)==null)return;
        UUID id=UUID.fromString(h.key(4));if(!guildManager.permissions().outranks(g,p.getUniqueId(),id))return;
        switch(e.getRawSlot()){
            case 11 -> guildManager.changeRank(p,id,1);
            case 15 -> guildManager.changeRank(p,id,-1);
            case 22 -> guildManager.kickMember(p,g.getName(),id);
            default -> {return;}
        }
        Bukkit.getScheduler().runTask(plugin,()->{if(g.hasMember(id))GuildMemberEditGUI.openEditGUI(p,g,id);else GuildGUI.openGuildInfoGUI(p,g,0);});
    }
    @EventHandler public void onJoin(org.bukkit.event.player.PlayerJoinEvent e){guildManager.touch(e.getPlayer());}
    @EventHandler public void onQuit(org.bukkit.event.player.PlayerQuitEvent e){guildManager.disconnect(e.getPlayer());}
}
