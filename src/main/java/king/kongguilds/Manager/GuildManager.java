package king.kongguilds.Manager;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import king.kongguilds.Model.Guild;
import king.kongguilds.Model.Member;
import king.kongguilds.Model.TimedInvite;
import me.clip.placeholderapi.PlaceholderAPI;
import net.md_5.bungee.api.ChatColor;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

import java.io.*;
import java.util.*;

public class GuildManager {
    private static GuildManager instance;
    private final JavaPlugin plugin;
    private final GuildPermissions permissions;
    public GuildPermissions permissions(){return permissions;}
    private static final Map<String, Guild> guilds = new HashMap<>();
    private final File guildFolder;
    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();
    private final Map<UUID, TimedInvite> pendingInvites = new HashMap<>();
    private final Map<String, UUID> guildStorageLock = new HashMap<>();
    private final MessageManager messageManager;
    private final Set<UUID> guildChatMode = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private final Map<String, Map<String, List<UUID>>> itemRequests = new HashMap<>();
    public static final int[] DONATE_SLOTS = {
            0,1,2,3,4,5,6,
            9,10,11,12,13,14,15,
            18,19,20,21,22,23,24,
            27,28,29,30,31,32,33
    };


    public GuildManager(JavaPlugin plugin, MessageManager messageManager) {
        this.plugin = plugin;
        this.permissions=new GuildPermissions(plugin);
        instance = this; // Gán instance
        this.messageManager = messageManager;
        this.guildFolder = new File(plugin.getDataFolder(), "Guilds");
        createGuildFolder();
    }

    public static Map<String, Guild> getGuilds() {
        return guilds;
    }


    public static GuildManager getInstance() {
        return instance;
    }

    private void createGuildFolder() {
        if (!guildFolder.exists()) guildFolder.mkdirs();
    }

    public enum CreateResult {
        SUCCESS,
        ALREADY_IN_GUILD,
        NAME_EXISTS,
        INVALID_NAME
    }

    public CreateResult createGuild(Player leader, String rawName) {
        if (getPlayerGuild(leader) != null) {
            return CreateResult.ALREADY_IN_GUILD;
        }

        String name = rawName.trim();

        if (!name.matches("[A-Za-z0-9_-]{3,16}")) {
            return CreateResult.INVALID_NAME;
        }

        if (guilds.keySet().stream().anyMatch(k->k.equalsIgnoreCase(name))) {
            return CreateResult.NAME_EXISTS;
        }

        Guild guild = new Guild(name, leader.getUniqueId(), plugin);
        guilds.put(name, guild);

        saveGuildSync(name);

        leader.sendMessage("§aTạo guild §e" + name + " §athành công!");
        return CreateResult.SUCCESS;
    }

    public boolean leaveGuild(Player player) {
        Guild guild = getPlayerGuild(player);
        if (guild == null) return false;

        UUID uuid = player.getUniqueId();

        // ❌ Leader không được leave
        if (guild.getLeader().equals(uuid)) {
            player.sendMessage("§cLeader không thể rời guild. Hãy disband hoặc chuyển quyền.");
            return false;
        }

        Member member = guild.getMembers().get(uuid);
        if (member == null) return false;

        guild.kickMember(uuid);cleanupMember(guild,uuid);
        saveGuildSync(guild.getName());audit(guild,uuid,"LEAVE",uuid,player.getName());

        player.sendMessage("§aBạn đã rời guild §e" + guild.getName());
        return true;
    }

    public boolean disbandGuild(Player leader) {
        Guild guild = getPlayerGuild(leader);
        if (guild == null) return false;

        if (!guild.getLeader().equals(leader.getUniqueId())) {
            leader.sendMessage("§cChỉ Leader mới có thể disband guild.");
            return false;
        }

        broadcastToGuild(plugin, guild,
                "§cGuild đã bị disband bởi §e" + leader.getName());

        removeGuild(guild.getName());
        return true;
    }


    public void removeGuild(String name) {
        // 1. Xóa khỏi danh sách bộ nhớ
        Guild guild = guilds.remove(name);
        if(guild!=null){for(UUID id:guild.getMembers().keySet())cleanupMember(guild,id);pendingInvites.entrySet().removeIf(e->e.getValue().getGuildName().equalsIgnoreCase(name));itemRequests.remove(name);}

        File guildFile = new File(guildFolder, name + ".json");
        if (guildFile.exists()) {
            guildFile.delete();
        }

        // Log
        Bukkit.getLogger().info("Đã xóa guild '" + name + "'");
    }

    public Guild getGuild(String name) {
        synchronized (guilds) {
            return name==null?null:guilds.values().stream().filter(g->g.getName().equalsIgnoreCase(name)).findFirst().orElse(null);
        }
    }

    public List<Guild> getAllGuilds() {
        synchronized (guilds) {
            return new ArrayList<>(guilds.values());
        }
    }

    public void asyncLoadGuilds(Runnable onComplete) {
        File[] files = guildFolder.listFiles((dir, name) -> name.endsWith(".json"));
        if (files == null || files.length == 0) {
            if (onComplete != null) onComplete.run();
            return;
        }

        List<File> fileList = Arrays.asList(files);
        Iterator<File> iterator = fileList.iterator();

        new BukkitRunnable() {
            int loaded = 0;
            final int MAX_PER_TICK = 3;

            @Override
            public void run() {
                int count = 0;
                while (iterator.hasNext() && count < MAX_PER_TICK) {
                    File file = iterator.next();
                    try (FileReader reader = new FileReader(file)) {
                        Guild guild = gson.fromJson(reader, Guild.class);
                        guild.setPlugin(plugin);
                        if(guild.getLeader()==null||!guild.hasMember(guild.getLeader()))throw new IllegalStateException("Guild thiếu Leader hợp lệ");
                        for(var entry:guild.getMembers().entrySet()){entry.getValue().setRank(permissions.rank(guild,entry.getKey()).name());}
                        synchronized (guilds) {
                            guilds.put(guild.getName(), guild); // ✅ normalize key
                        }
                        loaded++;
                        Bukkit.getLogger().info("[GuildLoad] Loaded: " + guild.getName());
                    } catch (Exception e) {
                        Bukkit.getLogger().warning("[GuildLoad] Error: " + file.getName());
                        e.printStackTrace();
                    }
                    count++;
                }

                if (!iterator.hasNext()) {
                    Bukkit.getLogger().info("[GuildLoad] Hoàn tất load " + loaded + " guilds.");
                    if (onComplete != null) {
                        // ✅ Chạy callback trên main thread
                        Bukkit.getScheduler().runTask(plugin, onComplete);
                    }
                    this.cancel();
                }
            }
        }.runTaskTimer(plugin, 0L, 2L);
    }


//    public void asyncLoadGuilds() {
//        new BukkitRunnable() {
//            @Override
//            public void run() {
//                File[] files = guildFolder.listFiles((dir, name) -> name.endsWith(".json"));
//                if (files != null) {
//                    for (File file : files) {
//                        try (FileReader reader = new FileReader(file)) {
//                            Guild guild = gson.fromJson(reader, Guild.class);
//                            guild.setPlugin(plugin);
//                            guild.loadSharedStorage();
//                            synchronized (guilds) {
//                                guilds.put(guild.getName(), guild);
//                            }
//                            Bukkit.getLogger().info("[AsyncLoad] Loaded guild: " + guild.getName());
//                        } catch (Exception e) {
//                            Bukkit.getLogger().warning("[AsyncLoad] Failed to load guild from " + file.getName());
//                            e.printStackTrace();
//                        }
//                    }
//                }
//            }
//        }.runTaskAsynchronously(plugin);
//    }

    private void validateAndFixGuildUUIDs(Guild guild) {
        // Fix leader UUID nếu null
        if (guild.getLeader() == null) {
            Bukkit.getLogger().warning("Guild " + guild.getName() + " has null leader UUID!");
            // Có thể tìm UUID từ tên leader nếu có
            // guild.setLeader(Bukkit.getOfflinePlayer(leaderName).getUniqueId());
        }

        // Fix member UUIDs nếu null
        if (guild.getMembers() != null) {
            for (Member member : guild.getMembers().values()) {
                if (member != null && member.getUUID() == null && member.getName() != null) {
                    UUID fixedUUID = Bukkit.getOfflinePlayer(member.getName()).getUniqueId();
                    member.setUUID(fixedUUID);
                    Bukkit.getLogger().info("Fixed UUID for member: " + member.getName() + " -> " + fixedUUID);
                }
            }
        }
    }

    public void saveGuildSync(String name) {
        Guild guild = guilds.get(name);
        if (guild != null) {
            guild.saveSharedStorage();

            try {
                java.nio.file.Path dst=new File(guildFolder,name+".json").toPath();
                java.nio.file.Path tmp=java.nio.file.Files.createTempFile(guildFolder.toPath(),"guild-",".tmp");
                java.nio.file.Files.writeString(tmp,gson.toJson(guild),java.nio.charset.StandardCharsets.UTF_8);
                try{java.nio.file.Files.move(tmp,dst,java.nio.file.StandardCopyOption.ATOMIC_MOVE,java.nio.file.StandardCopyOption.REPLACE_EXISTING);}catch(java.nio.file.AtomicMoveNotSupportedException ex){java.nio.file.Files.move(tmp,dst,java.nio.file.StandardCopyOption.REPLACE_EXISTING);}
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }

    public void addMember(String guildName, String playerName, UUID memberId, String rankName, String memberType, int points) {
        Guild guild = getGuild(guildName);
        if (guild != null && guild.getMembers().size()<permissions.limit(guild) && guilds.values().stream().noneMatch(g->g.hasMember(memberId))) {
            Guild.RankType rank;
            try {
                // Chuyển rankName string thành RankType enum (chuyển "-" thành "_" và uppercase)
                rank = Guild.RankType.parse(rankName);
            } catch (IllegalArgumentException e) {
                // Nếu rank không hợp lệ thì dùng MEMBER mặc định
                rank = Guild.RankType.MEMBER;
            }
            guild.addMember(memberId, playerName, rank==Guild.RankType.LEADER?Guild.RankType.COLEADER:rank, memberType, points);
            saveGuildSync(guildName);
        }
    }

    public boolean kickMemberAsAdmin(String guildName, UUID targetId) {
        Guild guild = getGuild(guildName);
        if (guild == null || !guild.hasMember(targetId)) return false;

        if(guild.getLeader().equals(targetId))return false;
        guild.kickMember(targetId);cleanupMember(guild,targetId);saveGuildSync(guild.getName());audit(guild,null,"ADMIN_KICK",targetId,"");
        return true;
    }



    public void kickMember(Player kicker, String guildName, UUID targetId) {
        Guild guild = getGuild(guildName);
        if (guild == null || !guild.hasMember(targetId)) return;

        UUID kickerId = kicker.getUniqueId();
        if (!guild.hasMember(kickerId)) {
            kicker.sendMessage("§cBạn không phải thành viên của guild này.");
            return;
        }

        if (kickerId.equals(targetId)) {
            kicker.sendMessage("§cBạn không thể kick chính mình!");
            return;
        }

        Member kickerInfo = guild.getMembers().get(kickerId);
        Member targetInfo = guild.getMembers().get(targetId);

        // Giờ gọi getRank() của Member trả về String rank chứ không phải Guild.RankType
        String kickerRankString = kickerInfo.getRank();
        String targetRankString = targetInfo.getRank();

        // Nếu muốn so sánh với enum RankType, cần chuyển String sang enum
        Guild.RankType kickerRank = Guild.RankType.parse(kickerRankString);
        Guild.RankType targetRank = Guild.RankType.parse(targetRankString);


        if (!permissions.allows(guild,kickerId,GuildPermissions.Action.KICK)||!permissions.outranks(guild,kickerId,targetId)) {
            kicker.sendMessage("§cBạn không có quyền kick thành viên này.");
            return;
        }

        if (targetRank == Guild.RankType.LEADER) {
            kicker.sendMessage("§cKhông thể kick Leader!");
            return;
        }
        guild.kickMember(targetId);cleanupMember(guild,targetId);saveGuildSync(guild.getName());audit(guild,kickerId,"KICK",targetId,targetInfo.getName());
        kicker.sendMessage("§aĐã kick thành viên " + targetInfo.getName());
    }


    public void inviteMember(UUID playerId, String guildName) {
        // Thời gian timeout là 60 giây (60 * 1000 ms)
        pendingInvites.put(playerId, new TimedInvite(guildName, 60_000));
    }

    public void acceptInvite(Player player) {
        UUID playerId = player.getUniqueId();
        TimedInvite invite = pendingInvites.get(playerId);
        if(getPlayerGuild(player)!=null){pendingInvites.remove(playerId);player.sendMessage("§cBạn đã thuộc một guild.");return;}
        if(invite!=null&&getGuild(invite.getGuildName())==null){pendingInvites.remove(playerId);player.sendMessage("§cGuild không còn tồn tại.");return;}

        if (invite != null) {
            if (invite.isExpired()) {
                pendingInvites.remove(playerId);
                player.sendMessage("§cLời mời đã hết hạn!");
                return;
            }

            Guild invited=getGuild(invite.getGuildName());if(invited.getMembers().size()>=permissions.limit(invited)){player.sendMessage("§cGuild đã đủ thành viên.");return;}
            addMember(invite.getGuildName(), player.getName(), playerId, "Rank 1", "Member", 0);
            if(!invited.hasMember(playerId))return;audit(invited,playerId,"JOIN",playerId,player.getName());
            pendingInvites.remove(playerId);
            player.sendMessage("§aBạn đã gia nhập bang hội " + invite.getGuildName());
        } else {
            player.sendMessage("§cKhông có lời mời nào!");
        }
    }

    public void rejectInvite(UUID playerId) {
        pendingInvites.remove(playerId);
    }

    public Map<UUID, TimedInvite> getPendingInvites() {
        return pendingInvites;
    }

    public Guild getPlayerGuild(Player player) {
        UUID playerId = player.getUniqueId();
        for (Guild guild : guilds.values()) {
            if (guild.hasMember(playerId)) {
                return guild;
            }
        }
        return null;
    }

    public Guild getGuildByName(String name) {
        if (name == null) return null;
        return getGuild(name);
    }

    public boolean hasGuildGUI(Player player) {
        Guild guild = getPlayerGuild(player);
        return guild != null;
    }

    public boolean isGuildLeader(Player player) {
        UUID playerId = player.getUniqueId();
        for(Guild guild : guilds.values()){
            if(guild.getLeader().equals(playerId)){
                return true;
            }
        }
        return false;
    }

    public boolean isCoLeader(Player player) {
        Guild guild = getPlayerGuild(player);
        if (guild == null) return false;

        Member info = guild.getMembers().get(player.getUniqueId());
        // Ở đây, rank là String lưu trong field 'rank', nếu bạn dùng "Co-Leader" làm rank
        return info != null && Guild.RankType.parse(info.getRank())==Guild.RankType.COLEADER;
    }

    public void updateMemberPoints(String guildName, UUID memberId, int points) {
        Guild guild = getGuild(guildName);
        Bukkit.getLogger().info("[GuildDebug] guildName truyền vào = " + guildName);
        Bukkit.getLogger().info("[GuildDebug] guild keys hiện có = " + guilds.keySet());

        if (guild == null) {
            Bukkit.getLogger().warning("[DonateDebug] Guild null: " + guildName);
            return;
        }

        if (!guild.hasMember(memberId)) {
            Bukkit.getLogger().warning("[DonateDebug] Member không tồn tại trong guild: " + memberId);
            return;
        }

        Member info = guild.getMembers().get(memberId);

        if (info == null) {
            Bukkit.getLogger().warning("[DonateDebug] Member object null: " + memberId);
            return;
        }

        int oldScore = info.getScore();
        int newScore = (int)Math.max(0,Math.min(Integer.MAX_VALUE,(long)oldScore+points));

        Bukkit.getLogger().info("[DonateDebug] Update điểm cho "
                + info.getName()
                + " | Cũ=" + oldScore
                + " | +=" + points
                + " | Mới=" + newScore);

        info.setScore(newScore);

        // 🔥 VERIFY NGAY SAU PUT
        Member verify = guild.getMembers().get(memberId);
        Bukkit.getLogger().info("[DonateDebug] Verify score sau update = " + verify.getScore());
    }


    public void addExpToGuild(Player player, int amount) {
        Guild guild = getPlayerGuild(player);
        if (guild != null) {
            guild.addExp(amount);
            saveGuildSync(guild.getName());
        }
    }

    public void toggleGuildChat(Player player) {
        UUID uuid = player.getUniqueId();
        if (guildChatMode.contains(uuid)) {
            guildChatMode.remove(uuid);
            player.sendMessage(ChatColor.YELLOW + "Đã tắt chế độ chat guild.");
        } else {
            guildChatMode.add(uuid);
            player.sendMessage(ChatColor.GREEN + "Đã bật chế độ chat guild.");
        }
    }

    public boolean isInGuildChatMode(UUID uuid) {
        return guildChatMode.contains(uuid);
    }

    public String formatGuildChatMessage(Guild guild, Player sender, String message) {
        Member senderInfo = guild.getMembers().get(sender.getUniqueId());
        String rankName = senderInfo != null ? permissions.display(permissions.rank(guild,sender.getUniqueId())) : "Member";

        String format = "§7[§b{rank}§7] §e{player}§7: §f{message}";
        return format
                .replace("{player}", sender.getName())
                .replace("{rank}", rankName)
                .replace("{message}", message);
    }

    // ✅ Gửi tin nhắn guild chat đã xử lý placeholder
    public void sendGuildMessage(JavaPlugin plugin, Guild guild, Player sender, String message) {
        String formatted = formatGuildChatMessage(guild, sender, message);

        // Duyệt danh sách người chơi online trong guild, xử lý Placeholder và gửi trong 1 task
        List<Player> onlineMembers = new ArrayList<>();
        for (UUID memberId : guild.getMembers().keySet()) {
            Player member = Bukkit.getPlayer(memberId);
            if (member != null && member.isOnline()) {
                onlineMembers.add(member);
            }
        }

        // Duyệt offline → không tạo task nếu rỗng
        if (onlineMembers.isEmpty()) return;

        Bukkit.getScheduler().runTask(plugin, () -> {
            for (Player member : onlineMembers) {
                String parsedMessage = Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")?PlaceholderAPI.setPlaceholders(member, formatted):formatted;
                member.sendMessage(parsedMessage);
            }
        });
    }

    public void broadcastToGuild(JavaPlugin plugin, Guild guild, String message) {
        List<Player> onlineMembers = new ArrayList<>();
        for (UUID memberId : guild.getMembers().keySet()) {
            Player member = Bukkit.getPlayer(memberId);
            if (member != null && member.isOnline()) {
                onlineMembers.add(member);
            }
        }

        if (onlineMembers.isEmpty()) return;

        Bukkit.getScheduler().runTask(plugin, () -> {
            for (Player member : onlineMembers) {
                String parsedMessage = Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")?PlaceholderAPI.setPlaceholders(member, message):message;
                member.sendMessage(parsedMessage);
            }
        });
    }

    public Map<String, List<UUID>> getItemRequestMap(String guildName) {
        return itemRequests.getOrDefault(guildName, new HashMap<>());
    }



    public void requestItem(String guildName, ItemStack item, UUID playerId) {
        String key = itemKey(item);

        List<UUID> queue=itemRequests.computeIfAbsent(guildName,g->new HashMap<>()).computeIfAbsent(key,k->new ArrayList<>());if(!queue.contains(playerId))queue.add(playerId);
    }

    public List<UUID> getItemRequesters(String guildName, ItemStack item) {
        Map<String, List<UUID>> guildMap = itemRequests.get(guildName);
        if (guildMap == null) return new ArrayList<>();
        return guildMap.getOrDefault(itemKey(item), new ArrayList<>());
    }


    public void clearItemRequest(String guildName, ItemStack item) {
        Map<String, List<UUID>> guildMap = itemRequests.get(guildName);
        if (guildMap == null) return;

        guildMap.remove(itemKey(item));

        if (guildMap.isEmpty()) {
            itemRequests.remove(guildName);
        }
    }

    public String itemKey(ItemStack item) {
        return Base64.getEncoder().encodeToString(item.serializeAsBytes());
    }

    public void approveRequest(Player leader, ItemStack item){
        Guild g=getPlayerGuild(leader);if(g==null)return;
        if(!permissions.allows(g,leader.getUniqueId(),GuildPermissions.Action.APPROVE))return;
        ItemStack real=getItemFromStorageByKey(g,itemKey(item));if(real==null){leader.sendMessage("§cVật phẩm không còn trong kho.");return;}
        List<UUID> requests=getItemRequesters(g.getName(),real);if(requests.isEmpty())return;
        UUID id=requests.get(0);Player p=Bukkit.getPlayer(id);Member member=g.getMembers().get(id);
        if(member==null){requests.remove(0);leader.sendMessage("§cNgười xin đã rời guild.");return;}
        if(p==null){leader.sendMessage("§cNgười xin đang offline.");return;}
        if(!permissions.allows(g,id,GuildPermissions.Action.REQUEST)){leader.sendMessage("§cNgười xin không còn quyền yêu cầu vật phẩm.");return;}
        int cost=ItemValueCalculator.points(real);if(cost<=0||member.getScore()<cost){leader.sendMessage("§cKhông đủ điểm.");return;}
        int room=0;for(ItemStack slot:p.getInventory().getStorageContents()){if(slot==null||slot.getType().isAir())room+=real.getMaxStackSize();else if(slot.isSimilar(real))room+=Math.max(0,real.getMaxStackSize()-slot.getAmount());}
        if(room<real.getAmount()){leader.sendMessage("§cTúi đồ người nhận đã đầy.");return;}
        ItemStack grant=real.clone();removeItemFromStorage(g,real);updateMemberPoints(g.getName(),id,-cost);
        p.getInventory().addItem(grant);clearItemRequest(g.getName(),grant);saveGuildSync(g.getName());p.sendMessage("§aĐã nhận vật phẩm từ kho Guild.");
    }

    public ItemStack getItemFromStorageByKey(Guild guild, String key) {
        if (guild == null) return null;

        Inventory storage = guild.getSharedStorageInventory();
        if (storage == null) return null;

        for (ItemStack item : storage.getContents()) {
            if (item == null || item.getType().isAir()) continue;

            if (itemKey(item).equals(key)) {
                return item;
            }
        }
        return null;
    }

    public void removeItemFromStorage(Guild guild, ItemStack item) {
        Inventory storage = guild.getSharedStorageInventory();

        for (int i = 0; i < storage.getSize(); i++) {
            ItemStack s = storage.getItem(i);
            if (s == null) continue;

            if (itemKey(s)
                    .equals(itemKey(item))) {
                storage.setItem(i, null);
                return;
            }
        }
    }


    public boolean isInGuildChat(UUID playerId) {
        return guildChatMode.contains(playerId);
    }


    public boolean invite(Player actor,Player target){
        Guild g=getPlayerGuild(actor);
        if(!permissions.allows(g,actor.getUniqueId(),GuildPermissions.Action.INVITE)){actor.sendMessage("§cBạn không có quyền mời.");return false;}
        if(g.getMembers().size()>=permissions.limit(g)){actor.sendMessage("§cGuild đã đủ thành viên.");return false;}
        if(getPlayerGuild(target)!=null){actor.sendMessage("§cNgười chơi đã có Guild.");return false;}
        inviteMember(target.getUniqueId(),g.getName());audit(g,actor.getUniqueId(),"INVITE",target.getUniqueId(),target.getName());return true;
    }
    public UUID findMember(Guild g,String name){
        if(g==null||name==null)return null;
        return g.getMembers().entrySet().stream().filter(e->e.getKey().toString().equalsIgnoreCase(name)||name.equalsIgnoreCase(e.getValue().getName())).map(Map.Entry::getKey).findFirst().orElse(null);
    }
    public boolean changeRank(Player actor,UUID target,int delta){
        Guild g=getPlayerGuild(actor);UUID id=actor.getUniqueId();
        if(!permissions.allows(g,id,GuildPermissions.Action.EDIT_RANK)||!permissions.outranks(g,id,target)){actor.sendMessage("§cKhông có quyền chỉnh cấp bậc thành viên này.");return false;}
        Guild.RankType old=permissions.rank(g,target);int next=old.getLevel()+delta;
        if(next<1||next>=permissions.rank(g,id).getLevel()||next>=5){actor.sendMessage("§cCấp bậc không hợp lệ.");return false;}
        Guild.RankType rank=Guild.RankType.fromLevel(next);g.getMembers().get(target).setRank(rank.name());saveGuildSync(g.getName());
        audit(g,id,delta>0?"PROMOTE":"DEMOTE",target,old.name()+" -> "+rank.name());actor.sendMessage("§aĐã đổi cấp bậc thành "+permissions.display(rank));return true;
    }
    public boolean transfer(Player actor,UUID target){
        Guild g=getPlayerGuild(actor);UUID id=actor.getUniqueId();
        if(!permissions.allows(g,id,GuildPermissions.Action.TRANSFER)||target==null||!g.hasMember(target)||target.equals(id)){actor.sendMessage("§cKhông thể chuyển chủ Guild.");return false;}
        g.transferLeader(target);saveGuildSync(g.getName());audit(g,id,"TRANSFER",target,"");broadcastToGuild(plugin,g,"§aGuild có chủ mới: "+g.getMembers().get(target).getName());return true;
    }
    private void cleanupMember(Guild g,UUID id){
        guildChatMode.remove(id);pendingInvites.remove(id);
        Map<String,List<UUID>> requests=itemRequests.get(g.getName());if(requests!=null){requests.values().forEach(list->list.remove(id));requests.entrySet().removeIf(e->e.getValue().isEmpty());}
    }
    public void touch(Player player){
        Guild g=getPlayerGuild(player);if(g==null)return;Member m=g.getMembers().get(player.getUniqueId());m.setName(player.getName());m.setLastSeen(System.currentTimeMillis());saveGuildSync(g.getName());
    }
    public void disconnect(Player player){touch(player);guildChatMode.remove(player.getUniqueId());}
    public void audit(Guild g,UUID actor,String action,UUID target,String detail){
        try{var dir=plugin.getDataFolder().toPath().resolve("audit");java.nio.file.Files.createDirectories(dir);
            Map<String,Object> record=new LinkedHashMap<>();record.put("time",java.time.Instant.now().toString());record.put("guild",g.getName());record.put("actor",actor);record.put("action",action);record.put("target",target);record.put("detail",detail);
            java.nio.file.Files.writeString(dir.resolve("membership.jsonl"),new Gson().toJson(record)+System.lineSeparator(),java.nio.charset.StandardCharsets.UTF_8,java.nio.file.StandardOpenOption.CREATE,java.nio.file.StandardOpenOption.APPEND);
        }catch(IOException ex){plugin.getLogger().warning("Không ghi được audit: "+ex.getMessage());}
    }
}
