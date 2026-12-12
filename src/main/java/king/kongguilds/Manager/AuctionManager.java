package king.kongguilds.Manager;

import king.kongguilds.Main;
import king.kongguilds.Model.AuctionItem;
import king.kongguilds.Model.Guild;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitRunnable;
import su.nightexpress.excellenteconomy.api.ExcellentEconomyAPI;

import java.util.*;

public class AuctionManager {

    private final Main plugin;

    private ExcellentEconomyAPI economy;

    /*
     * Tất cả auction đang hoạt động.
     */
    private final Map<String, AuctionItem> auctions =
            new LinkedHashMap<>();

    /*
     * 30 phút
     */
    private static final long AUCTION_DURATION =
            30L * 60L * 1000L;

    /*
     * Giá khởi điểm.
     */
    private static final double START_PRICE = 100.0;

    /*
     * Mỗi lần đấu phải cao hơn giá hiện tại
     * ít nhất số này.
     */
    private static final double BID_INCREMENT = 100.0;

    public AuctionManager(Main plugin) {

        this.plugin = plugin;

        setupEconomy();

        startAuctionTask();
    }

    /*
     * =====================================================
     * VAULT ECONOMY
     * =====================================================
     */

    private void setupEconomy() {

        if (plugin.getServer()
                .getPluginManager()
                .getPlugin("ExcellentEconomy") == null) {

            plugin.getLogger().severe(
                    "Không tìm thấy ExcellentEconomy!"
            );

            return;
        }

        var rsp =
                plugin.getServer()
                        .getServicesManager()
                        .getRegistration(
                                ExcellentEconomyAPI.class
                        );

        if (rsp == null) {

            plugin.getLogger().severe(
                    "Không tìm thấy ExcellentEconomy API!"
            );

            return;
        }

        economy = rsp.getProvider();

        plugin.getLogger().info(
                "Auction Economy: ExcellentEconomy"
        );
    }

    public boolean isEconomyReady() {
        return economy != null;
    }

    /*
     * =====================================================
     * TẠO AUCTION
     * =====================================================
     */

    public List<AuctionItem> createAuctions(
            Guild guild,
            List<ItemStack> drops
    ) {

        List<AuctionItem> created =
                new ArrayList<>();

        if (guild == null || drops == null) {
            return created;
        }

        for (ItemStack item : drops) {

            if (item == null || item.getType() == Material.AIR) {
                continue;
            }

            String id =
                    UUID.randomUUID().toString();

            AuctionItem auction =
                    new AuctionItem(
                            id,
                            guild.getName(),
                            item,
                            AUCTION_DURATION
                    );

            auctions.put(
                    id,
                    auction
            );

            created.add(auction);
        }

        return created;
    }

    /*
     * =====================================================
     * ĐẶT GIÁ
     * =====================================================
     */

    public synchronized boolean placeBid(
            Player player,
            String auctionId,
            double amount
    ) {

        if (player == null) {
            return false;
        }

        if (economy == null) {
            player.sendMessage("§cHệ thống tiền chưa sẵn sàng.");
            return false;
        }

        if (amount <= 0) {
            player.sendMessage("§cSố tiền đấu giá không hợp lệ.");
            return false;
        }

        AuctionItem auction = auctions.get(auctionId);

        if (auction == null) {
            player.sendMessage("§cPhiên đấu giá không tồn tại.");
            return false;
        }

        if (auction.isExpired()) {
            player.sendMessage("§cPhiên đấu giá đã kết thúc.");
            return false;
        }

        Guild guild =
                GuildManager.getGuilds()
                        .get(auction.getGuildName());

        if (guild == null) {
            player.sendMessage("§cKhông tìm thấy Guild.");
            return false;
        }

        if (!guild.hasMember(player.getUniqueId())) {
            player.sendMessage("§cBạn không phải thành viên Guild.");
            return false;
        }

        double minimumBid;

        if (auction.getHighestBid() <= 0) {
            minimumBid = START_PRICE;
        } else {
            minimumBid =
                    auction.getHighestBid()
                            + BID_INCREMENT;
        }

        if (amount < minimumBid) {
            player.sendMessage(
                    "§cGiá tối thiểu: §e$"
                            + format(minimumBid)
            );
            return false;
        }

        // ExcellentEconomy
        double balance =
                economy.getBalance(
                        player,
                        "coin"
                );

        if (balance < amount) {
            player.sendMessage("§cBạn không đủ tiền.");
            return false;
        }

        // Trừ tiền ngay khi đặt giá
        boolean withdrawn =
                economy.withdraw(
                        player,
                        "coin",
                        amount
                );

        if (!withdrawn) {
            player.sendMessage("§cKhông thể trừ tiền.");
            return false;
        }

        // Cộng dồn tiền đã giữ
        auction.addHeldMoney(
                player.getUniqueId(),
                amount
        );

        // Cập nhật giá cao nhất
        auction.setHighestBid(
                amount,
                player.getUniqueId()
        );

        // Lưu lịch sử
        auction.addHistory(
                player.getUniqueId(),
                amount
        );

        broadcastBid(
                auction,
                player,
                amount
        );

        return true;
    }

    /*
     * =====================================================
     * KẾT THÚC AUCTION
     * =====================================================
     */

    private synchronized void finishAuction(
            AuctionItem auction
    ) {

        if (auction == null) {
            return;
        }

        if (!auctions.containsKey(
                auction.getId()
        )) {
            return;
        }

        Guild guild =
                GuildManager.getGuilds()
                        .get(auction.getGuildName());

        /*
         * =================================================
         * KHÔNG CÓ NGƯỜI ĐẤU
         * =================================================
         */

        if (auction.getHighestBidder() == null) {

            broadcastGuild(
                    guild,
                    "§ePhiên đấu giá §f"
                            + getItemName(
                            auction.getItem()
                    )
                            + " §eđã kết thúc nhưng không có ai đấu."
            );

            auctions.remove(
                    auction.getId()
            );

            return;
        }

        UUID winner =
                auction.getHighestBidder();

        /*
         * =================================================
         * TỔNG TIỀN WINNER ĐÃ BỊ GIỮ
         * =================================================
         */

        double winningMoney =
                auction.getPlayerHeldMoney(
                        winner
                );

        /*
         * =================================================
         * HOÀN TIỀN NGƯỜI THUA
         * =================================================
         */

        for (Map.Entry<UUID, Double> entry :
                auction.getHeldMoney().entrySet()) {

            UUID uuid =
                    entry.getKey();

            double money =
                    entry.getValue();

            /*
             * Winner không được hoàn.
             */
            if (uuid.equals(winner)) {
                continue;
            }

            Player online =
                    Bukkit.getPlayer(uuid);

            if (online != null) {

                economy.deposit(
                        online,
                        "coin",
                        money
                );

                online.sendMessage(
                        "§e§lĐẤU GIÁ §8» §f"
                                + "Bạn đã thua phiên đấu giá "
                                + "§e"
                                + getItemName(
                                auction.getItem()
                        )
                                + "§f. "
                                + "Đã hoàn lại §a$"
                                + format(money)
                );

            } else {

                /*
                 * Người chơi offline:
                 * ExcellentEconomy hỗ trợ deposit bằng UUID async.
                 */
                economy.depositAsync(
                        uuid,
                        "coin",
                        money
                );
            }
        }

        /*
         * =================================================
         * CHIA TIỀN CHO GUILD
         * =================================================
         */

        if (guild != null &&
                !guild.getMembers().isEmpty() &&
                winningMoney > 0) {

            double share =
                    winningMoney
                            / guild.getMembers().size();

            for (UUID memberId :
                    guild.getMembers().keySet()) {

                Player onlineMember =
                        Bukkit.getPlayer(memberId);

                if (onlineMember != null) {

                    economy.deposit(
                            onlineMember,
                            "coin",
                            share
                    );

                    onlineMember.sendMessage(
                            "§6§lĐẤU GIÁ §8» §f"
                                    + "Guild nhận được §a$"
                                    + format(share)
                                    + " §ftừ phiên đấu giá."
                    );

                } else {

                    economy.depositAsync(
                            memberId,
                            "coin",
                            share
                    );
                }
            }
        }

        /*
         * =================================================
         * TRAO ITEM CHO WINNER
         * =================================================
         */

        Player winnerPlayer =
                Bukkit.getPlayer(winner);

        ItemStack reward =
                auction.getItem();

        if (winnerPlayer != null) {

            giveItem(
                    winnerPlayer,
                    reward
            );

            winnerPlayer.sendMessage(
                    "§6§lĐẤU GIÁ §8» §aBạn đã thắng!"
            );

            winnerPlayer.sendMessage(
                    "§7Vật phẩm: §f"
                            + getItemName(reward)
            );

            winnerPlayer.sendMessage(
                    "§7Giá đấu cuối: §e$"
                            + format(
                            auction.getHighestBid()
                    )
            );

            winnerPlayer.sendMessage(
                    "§7Tổng tiền đã giữ: §e$"
                            + format(winningMoney)
            );

        } else {

            plugin.getLogger().warning(
                    "Winner offline: "
                            + winner
                            + " | Item: "
                            + getItemName(reward)
                            + " | Chờ MailManager xử lý."
            );
        }

        /*
         * =================================================
         * THÔNG BÁO GUILD
         * =================================================
         */

        broadcastGuild(
                guild,
                "§6§lĐẤU GIÁ §8» §f"
                        + getItemName(reward)
                        + " §ađã kết thúc!"
                        + " §7Người thắng: §e"
                        + getPlayerName(winner)
        );

        /*
         * =================================================
         * XÓA AUCTION
         * =================================================
         */

        auctions.remove(
                auction.getId()
        );
    }

    /*
     * =====================================================
     * TASK KIỂM TRA AUCTION
     * =====================================================
     */

    private void startAuctionTask() {

        new BukkitRunnable() {

            @Override
            public void run() {

                if (auctions.isEmpty()) {
                    return;
                }

                List<AuctionItem> expired =
                        new ArrayList<>();

                for (AuctionItem auction :
                        auctions.values()) {

                    if (auction.isExpired()) {

                        expired.add(
                                auction
                        );
                    }
                }

                for (AuctionItem auction :
                        expired) {

                    finishAuction(
                            auction
                    );
                }
            }

        }.runTaskTimer(
                plugin,
                20L,
                20L
        );
    }

    /*
     * =====================================================
     * GETTERS
     * =====================================================
     */

    public AuctionItem getAuction(
            String id
    ) {

        return auctions.get(id);
    }

    public Collection<AuctionItem>
    getAuctions() {

        return Collections.unmodifiableCollection(
                auctions.values()
        );
    }

    public List<AuctionItem>
    getGuildAuctions(
            String guildName
    ) {

        List<AuctionItem> result =
                new ArrayList<>();

        for (AuctionItem auction :
                auctions.values()) {

            if (auction.getGuildName()
                    .equalsIgnoreCase(
                            guildName
                    )) {

                result.add(
                        auction
                );
            }
        }

        return result;
    }

    /*
     * =====================================================
     * GUI
     * =====================================================
     */

    public AuctionItem getAuctionFromGUI(
            Inventory inventory,
            int slot
    ) {

        if (inventory == null) {
            return null;
        }

        ItemStack item =
                inventory.getItem(slot);

        if (item == null || item.getType() == Material.AIR) {
            return null;
        }

        if (!item.hasItemMeta()) {
            return null;
        }

        NamespacedKey key =
                new NamespacedKey(
                        plugin,
                        "auction_id"
                );

        String auctionId =
                item.getItemMeta()
                        .getPersistentDataContainer()
                        .get(
                                key,
                                PersistentDataType.STRING
                        );

        if (auctionId == null ||
                auctionId.isEmpty()) {

            return null;
        }

        return getAuction(
                auctionId
        );
    }

    /*
     * =====================================================
     * ITEM
     * =====================================================
     */

    private void giveItem(
            Player player,
            ItemStack item
    ) {

        if (player == null ||
                item == null ||
                item.getType() == Material.AIR) {

            return;
        }

        Map<Integer, ItemStack> leftovers =
                player.getInventory()
                        .addItem(
                                item.clone()
                        );

        /*
         * Nếu inventory đầy thì thả ra đất.
         */
        for (ItemStack leftover :
                leftovers.values()) {

            if (leftover == null ||
                    leftover.getType() == Material.AIR) {

                continue;
            }

            player.getWorld()
                    .dropItemNaturally(
                            player.getLocation(),
                            leftover
                    );
        }
    }

    /*
     * =====================================================
     * BROADCAST BID
     * =====================================================
     */

    private void broadcastBid(
            AuctionItem auction,
            Player bidder,
            double amount
    ) {

        GuildManager guildManager =
                plugin.getGuildManager();

        Guild guild =
                guildManager.getGuildByName(
                        auction.getGuildName()
                );

        if (guild == null) {
            return;
        }

        broadcastGuild(
                guild,
                "§6§lĐẤU GIÁ §8» §e"
                        + bidder.getName()
                        + " §fđã ra giá §a$"
                        + format(amount)
                        + " §fcho §e"
                        + getItemName(
                        auction.getItem()
                )
        );
    }

    /*
     * =====================================================
     * BROADCAST GUILD
     * =====================================================
     */

    private void broadcastGuild(
            Guild guild,
            String message
    ) {

        if (guild == null) {
            return;
        }

        for (UUID uuid :
                guild.getMembers().keySet()) {

            Player player =
                    Bukkit.getPlayer(uuid);

            if (player != null) {

                player.sendMessage(
                        message
                );
            }
        }
    }

    /*
     * =====================================================
     * PLAYER NAME
     * =====================================================
     */

    private String getPlayerName(
            UUID uuid
    ) {

        Player online =
                Bukkit.getPlayer(uuid);

        if (online != null) {
            return online.getName();
        }

        OfflinePlayer offline =
                Bukkit.getOfflinePlayer(uuid);

        if (offline.getName() != null) {
            return offline.getName();
        }

        return uuid.toString();
    }

    /*
     * =====================================================
     * ITEM NAME
     * =====================================================
     */

    private String getItemName(
            ItemStack item
    ) {

        if (item != null &&
                item.hasItemMeta() &&
                item.getItemMeta()
                        .hasDisplayName()) {

            return item.getItemMeta()
                    .getDisplayName();
        }

        if (item == null) {
            return "Unknown Item";
        }

        return item.getType().name();
    }

    /*
     * =====================================================
     * FORMAT MONEY
     * =====================================================
     */

    private String format(
            double value
    ) {

        return String.format(
                Locale.US,
                "%,.0f",
                value
        );
    }
}