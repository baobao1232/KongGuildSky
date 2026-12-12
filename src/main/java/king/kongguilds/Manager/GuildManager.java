package king.kongguilds.Manager;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import king.kongguilds.Gui.GUIHolder;
import king.kongguilds.Gui.GUIType;
import king.kongguilds.Gui.GuildGUI;
import king.kongguilds.Main;
import king.kongguilds.Model.Guild;
import king.kongguilds.Model.Member;
import king.kongguilds.Model.TimedInvite;
import me.clip.placeholderapi.PlaceholderAPI;
import net.md_5.bungee.api.ChatColor;
import org.bukkit.*;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

import java.io.*;
import java.util.*;

public class GuildManager {
    private static GuildManager instance;
    private final JavaPlugin plugin;
    private static final Map<String, Guild> guilds = new HashMap<>();
    private final File guildFolder;
    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();
    private final Map<UUID, TimedInvite> pendingInvites = new HashMap<>();
    private final Map<String, UUID> guildStorageLock = new HashMap<>();
    private final MessageManager messageManager;
    private final Set<UUID> guildChatMode = new HashSet<>();
    private final Map<String, Map<String, List<UUID>>> itemRequests = new HashMap<>();
    private static final Map<UUID, TextDisplay> displays = new HashMap<>();
    private static final double HEIGHT_STAND = 2.5;
    private static final double HEIGHT_SNEAK = 2.2;

    public static final int[] DONATE_SLOTS = {
            0,1,2,3,4,5,6,
            9,10,11,12,13,14,15,
            18,19,20,21,22,23,24,
            27,28,29,30,31,32,33
    };


    public GuildManager(JavaPlugin plugin, MessageManager messageManager) {
        this.plugin = plugin;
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
        return createGuild(leader, rawName, "a", null, "");
    }

    public CreateResult createGuild(Player leader, String rawName,
                                    String colorCode, String iconId, String iconGlyph) {
        if (getPlayerGuild(leader) != null) {
            return CreateResult.ALREADY_IN_GUILD;
        }

        String name = rawName.trim();

        if (name.length() < 3 || name.length() > 16 || name.contains("/") || name.contains("\\") || name.contains(":" ) || name.chars().anyMatch(Character::isISOControl)) {
            return CreateResult.INVALID_NAME;
        }

        if (guilds.keySet().stream().anyMatch(k -> k.equalsIgnoreCase(name))) {
            return CreateResult.NAME_EXISTS;
        }

        Guild guild = new Guild(name, leader.getUniqueId(), plugin);
        guild.setColorCode(colorCode);
        guild.setIcon(iconId, iconGlyph);
        guilds.put(name, guild);

        saveGuildSync(name);
        update(leader); // hiện tag trên đầu ngay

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

        GuildSkillManager.remove(player);
        remove(player);
        guild.kickMember(uuid);
        saveGuildSync(guild.getName());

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

        // REMOVE GUILD SKILLS CỦA TẤT CẢ MEMBER ONLINE
        for (UUID memberId : guild.getMembers().keySet()) {
            Player member = Bukkit.getPlayer(memberId);

            if (member != null && member.isOnline()) {
                GuildSkillManager.remove(member);
                remove(member);
            }
        }

        broadcastToGuild(
                plugin,
                guild,
                "§cGuild đã bị disband bởi §e" + leader.getName()
        );

        removeGuild(guild.getName());

        return true;
    }

    public void removeGuild(String name) {
        // 1. Xóa khỏi danh sách bộ nhớ
        Guild guild = guilds.remove(name);

        File guildFile = new File(guildFolder, name + ".json");
        if (guildFile.exists()) {
            guildFile.delete();
        }

        // Log
        Bukkit.getLogger().info("Đã xóa guild '" + name + "'");
    }

    public Guild getGuild(String name) {
        synchronized (guilds) {
            return guilds.get(name);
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
//    //                            synchronized (guilds) {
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

            java.nio.file.Path tmp = null;
            try {
                java.nio.file.Path dst = new File(guildFolder, name + ".json").toPath();
                tmp = java.nio.file.Files.createTempFile(guildFolder.toPath(), "guild-", ".tmp");
                java.nio.file.Files.writeString(tmp, gson.toJson(guild), java.nio.charset.StandardCharsets.UTF_8);
                try {
                    java.nio.file.Files.move(tmp, dst, java.nio.file.StandardCopyOption.ATOMIC_MOVE, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                } catch (java.nio.file.AtomicMoveNotSupportedException e) {
                    java.nio.file.Files.move(tmp, dst, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                }
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }

    public void addMember(String guildName, String playerName, UUID memberId, String rankName, String memberType, int points) {
        Guild guild = getGuild(guildName);
        if (guild != null && guild.getMembers().size() < guild.getMaxMembers()
                && guilds.values().stream().noneMatch(g -> g.hasMember(memberId))) {
            Guild.RankType rank;
            try {
                // Chuyển rankName string thành RankType enum (chuyển "-" thành "_" và uppercase)
                rank = Guild.RankType.valueOf(rankName.toUpperCase().replace("-", "_"));
            } catch (IllegalArgumentException e) {
                // Nếu rank không hợp lệ thì dùng MEMBER mặc định
                rank = Guild.RankType.MEMBER;
            }
            guild.addMember(memberId, playerName, rank, memberType, points);

            Player target = Bukkit.getPlayer(memberId);

            if (target != null && target.isOnline()) {
                GuildSkillManager.apply(target, guild);
                update(target);
            }
            saveGuildSync(guild.getName());
        }
    }

    public boolean kickMemberAsAdmin(String guildName, UUID targetId) {
        Guild guild = getGuild(guildName);
        if (guild == null || !guild.hasMember(targetId) || targetId.equals(guild.getLeader())) return false;

        // Nếu đang online → tháo Guild Skill
        Player target = Bukkit.getPlayer(targetId);

        if (target != null && target.isOnline()) {
            GuildSkillManager.remove(target);
            remove(target);
        }

        // Sau đó mới kick khỏi Guild
        guild.kickMember(targetId);

        // Lưu Guild
        saveGuildSync(guild.getName());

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
        Guild.RankType kickerRank = Guild.RankType.valueOf(kickerRankString);
        Guild.RankType targetRank = Guild.RankType.valueOf(targetRankString);


        if (kickerRank != Guild.RankType.LEADER && kickerRank != Guild.RankType.OFFICER) {
            kicker.sendMessage("§cChỉ Leader hoặc Officer mới có quyền kick!");
            return;
        }

        if (targetRank == Guild.RankType.LEADER) {
            kicker.sendMessage("§cKhông thể kick Leader!");
            return;
        }
        Player target = Bukkit.getPlayer(targetId);

        if (target != null && target.isOnline()) {
            GuildSkillManager.remove(target);
            remove(target);
        }

        guild.kickMember(targetId);
        saveGuildSync(guild.getName());
        kicker.sendMessage("§aĐã kick thành viên " + targetInfo.getName());
    }


    public void inviteMember(UUID playerId, String guildName) {
        // Thời gian timeout là 60 giây (60 * 1000 ms)
        pendingInvites.put(playerId, new TimedInvite(guildName, 60_000));
    }

    public void acceptInvite(Player player) {
        UUID playerId = player.getUniqueId();
        TimedInvite invite = pendingInvites.get(playerId);
        if (getPlayerGuild(player) != null) {
            pendingInvites.remove(playerId);
            player.sendMessage("§cBạn đã thuộc một Guild.");
            return;
        }

        if (invite != null) {
            if (invite.isExpired()) {
                pendingInvites.remove(playerId);
                player.sendMessage("§cLời mời đã hết hạn!");
                return;
            }

            Guild invited = getGuild(invite.getGuildName());
            if (invited == null || invited.getMembers().size() >= invited.getMaxMembers()) {
                pendingInvites.remove(playerId);
                player.sendMessage("§cGuild không còn tồn tại hoặc đã đầy.");
                return;
            }
            addMember(invite.getGuildName(), player.getName(), playerId, "MEMBER", "Member", 0);
            if (!invited.hasMember(playerId)) return;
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
        return guilds.get(name.toLowerCase());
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
        return info != null && info.getRank().equalsIgnoreCase("Co-Leader");
    }

    public void updateMemberPoints(
            String guildName,
            UUID memberId,
            int points
    ) {

        Guild guild = getGuild(guildName);

        if (guild == null) {
            Bukkit.getLogger().warning(
                    "[DonateDebug] Guild null: " + guildName
            );
            return;
        }

        if (!guild.hasMember(memberId)) {
            Bukkit.getLogger().warning(
                    "[DonateDebug] Member không tồn tại trong guild: "
                            + memberId
            );
            return;
        }

        Member info = guild.getMembers().get(memberId);

        if (info == null) {
            Bukkit.getLogger().warning(
                    "[DonateDebug] Member object null: "
                            + memberId
            );
            return;
        }

        int oldScore = info.getScore();
        int newScore = oldScore + points;

        Bukkit.getLogger().info(
                "[DonateDebug] Update điểm cho "
                        + info.getName()
                        + " | Cũ=" + oldScore
                        + " | +=" + points
                        + " | Mới=" + newScore
        );

        Member updatedMember = new Member(
                info.getUUID(),
                info.getName(),
                info.getJoinDate(),
                info.getRank(),
                newScore
        );

        guild.getMembers().put(
                memberId,
                updatedMember
        );
    }

    public void addExpToGuild(Player player, int amount) {

        if (player == null || amount <= 0)
            return;

        Guild guild = getPlayerGuild(player);

        if (guild == null)
            return;


        // addExp() sẽ:
        // 1. Cộng totalContribution
        // 2. Cộng EXP level hiện tại
        // 3. Xử lý level up
        // 4. Giữ lại EXP dư
        guild.addExp(amount);
        refreshGuild(guild);

        saveGuildSync(guild.getName());

        // Refresh GUI SAU KHI score + EXP + level
        // đã được cập nhật đầy đủ
        refreshGuildGUIs(guild);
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
        String rankName = senderInfo != null ? senderInfo.getRank() : "Member";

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
                String parsedMessage = PlaceholderAPI.setPlaceholders(member, formatted);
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
                String parsedMessage = PlaceholderAPI.setPlaceholders(member, message);
                member.sendMessage(parsedMessage);
            }
        });
    }

    public Map<String, List<UUID>> getItemRequestMap(String guildName) {
        return itemRequests.getOrDefault(guildName, new HashMap<>());
    }



    public void requestItem(String guildName, ItemStack item, UUID playerId) {
        String key = itemKey(item);

        itemRequests
                .computeIfAbsent(guildName, g -> new HashMap<>())
                .computeIfAbsent(key, k -> new ArrayList<>())
                .add(playerId);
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
        return item.getType().toString() + ":" + item.getDurability();
    }

    public void approveRequest(Player leader, ItemStack item) {
        Guild g = getPlayerGuild(leader);
        List<UUID> requesters = getItemRequesters(g.getName(), item);

        if (requesters.isEmpty()) {
            leader.sendMessage("§cKhông có ai xin item này.");
            return;
        }

        UUID approved = requesters.get(0);
        Player approvedPlayer = Bukkit.getPlayer(approved);
        if (approvedPlayer != null) {
            approvedPlayer.getInventory().addItem(item);
            approvedPlayer.sendMessage("§aYêu cầu item của bạn đã được duyệt.");
        }

        // Tự động từ chối các người còn lại
        for (int i = 1; i < requesters.size(); i++) {
            UUID denied = requesters.get(i);
            Player deniedPlayer = Bukkit.getPlayer(denied);
            if (deniedPlayer != null) {
                deniedPlayer.sendMessage("§cYêu cầu item của bạn bị từ chối (người khác đã được duyệt).");
            }
        }

        clearItemRequest(g.getName(), item);
    }

    public ItemStack getItemFromStorageByKey(Guild guild, String key) {
        if (guild == null) return null;

        Inventory storage = guild.getSharedStorageInventory();
        if (storage == null) return null;

        for (ItemStack item : storage.getContents()) {
            if (item == null || item.getType() == Material.AIR) continue;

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

    private void refreshGuildGUIs(Guild guild) {

        if (guild == null)
            return;

        for (UUID memberId : guild.getMembers().keySet()) {

            Player player = Bukkit.getPlayer(memberId);

            if (player == null || !player.isOnline())
                continue;

            Inventory inventory =
                    player.getOpenInventory().getTopInventory();

            if (!(inventory.getHolder() instanceof GUIHolder holder))
                continue;

            if (holder.getType() != GUIType.GUILD_INFO
                    && holder.getType() != GUIType.DONATE)
                continue;

            GuildGUI.refreshGuildInfoGUI(
                    player,
                    guild
            );
        }
    }

    // NameTag hiện Guild Name
    private static String buildText(Guild guild) {
        String icon = guild.getIconGlyph().isEmpty() ? "" : guild.getIconGlyph() + " ";
        return icon + "§" + guild.getColorCode() + "§l" + guild.getName()
                + "\n§7Level " + guild.getLevel();
    }

    private static Location tagLoc(Player p) {
        return p.getLocation().add(0, p.isSneaking() ? HEIGHT_SNEAK : HEIGHT_STAND, 0);
    }

    /** Tạo lại tag cho player (gọi trên main thread). */
    public static void update(Player player) {
        remove(player);
        if (!player.isOnline() || player.isDead()) return;

        Guild guild = GuildManager.getInstance().getPlayerGuild(player);
        if (guild == null) return;

        TextDisplay td = player.getWorld().spawn(tagLoc(player), TextDisplay.class, d -> {
            d.setText(buildText(guild));
            d.setBillboard(Display.Billboard.CENTER);
            d.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            d.setSeeThrough(false);
            d.setShadowed(true);
            d.setPersistent(false);      // không lưu vào world
            d.setTeleportDuration(2);    // client nội suy khi teleport
        });

        player.hideEntity(Main.getInstance(), td); // chính chủ không thấy
        displays.put(player.getUniqueId(), td);
    }

    /** Chỉ đổi text (khi guild lên level), không spawn lại. */
    public static void refreshGuild(Guild guild) {
        String text = buildText(guild);
        for (UUID id : guild.getMembers().keySet()) {
            TextDisplay td = displays.get(id);
            if (td != null && td.isValid()) td.setText(text);
        }
    }

    public static void remove(Player player) {
        TextDisplay old = displays.remove(player.getUniqueId());
        if (old != null && old.isValid()) old.remove();
    }

    public static void removeAll() {
        displays.values().forEach(d -> { if (d.isValid()) d.remove(); });
        displays.clear();
    }

    public static void tickAll() {
        for (var entry : displays.entrySet()) {
            Player p = Bukkit.getPlayer(entry.getKey());
            TextDisplay td = entry.getValue();
            if (p == null || !td.isValid()) continue;

            td.teleport(tagLoc(p));

            boolean hidden = p.isInvisible() || p.getGameMode() == GameMode.SPECTATOR;
            td.setViewRange(hidden ? 0f : 1f);
        }
    }
}
