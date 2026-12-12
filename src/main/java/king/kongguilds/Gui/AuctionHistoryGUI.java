package king.kongguilds.Gui;

import king.kongguilds.Main;
import king.kongguilds.Manager.AuctionManager;
import king.kongguilds.Model.AuctionItem;
import king.kongguilds.Model.BidHistory;
import king.kongguilds.Model.Guild;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;

public class AuctionHistoryGUI {

    public static void open(
            Player player,
            Guild guild,
            AuctionItem auction
    ) {

        if (auction == null) {
            player.sendMessage(
                    "§cPhiên đấu giá không còn tồn tại."
            );
            return;
        }

        Inventory gui = Bukkit.createInventory(
                new GUIHolder(
                        GUIType.AUCTION_HISTORY,
                        0
                ),
                54,
                "§6§lLịch sử đấu giá"
        );

        render(gui, auction);

        player.openInventory(gui);
    }

    private static void render(
            Inventory gui,
            AuctionItem auction
    ) {

        // =====================================================
        // XÓA ITEM CŨ
        // =====================================================

        for (int i = 0; i < 45; i++) {
            gui.setItem(i, null);
        }

        // =====================================================
        // ITEM ĐẤU GIÁ
        // =====================================================

        ItemStack auctionItem =
                auction.getItem().clone();

        ItemMeta auctionMeta =
                auctionItem.getItemMeta();

        if (auctionMeta != null) {

            List<String> lore =
                    auctionMeta.hasLore()
                            ? new ArrayList<>(
                            auctionMeta.getLore()
                    )
                            : new ArrayList<>();

            lore.add(" ");
            lore.add("§6§lLỊCH SỬ ĐẤU GIÁ");
            lore.add(
                    "§7Giá hiện tại: §e$"
                            + formatMoney(
                            auction.getHighestBid()
                    )
            );

            auctionMeta.setLore(lore);
            auctionItem.setItemMeta(auctionMeta);
        }

        NamespacedKey auctionKey =
                new NamespacedKey(
                        Main.getInstance(),
                        "auction_id"
                );

        if (auctionMeta != null) {

            auctionMeta.getPersistentDataContainer().set(
                    auctionKey,
                    PersistentDataType.STRING,
                    auction.getId()
            );

            auctionItem.setItemMeta(auctionMeta);
        }

        gui.setItem(
                4,
                auctionItem
        );

        // =====================================================
        // LỊCH SỬ
        // =====================================================

        List<BidHistory> history =
                new ArrayList<>(
                        auction.getHistory()
                );

        /*
         * Mới nhất nằm trước.
         */
        history.sort(
                Comparator.comparingLong(
                        BidHistory::getTimestamp
                ).reversed()
        );

        /*
         * Tối đa 45 slot.
         */
        int slot = 9;

        for (BidHistory bid : history) {

            if (slot >= 45) {
                break;
            }

            gui.setItem(
                    slot,
                    createHistoryItem(bid)
            );

            slot++;
        }

        // =====================================================
        // KHÔNG CÓ LỊCH SỬ
        // =====================================================

        if (history.isEmpty()) {

            gui.setItem(
                    22,
                    createItem(
                            Material.BARRIER,
                            "§cChưa có lượt đấu giá",
                            "§7Hiện tại chưa có ai",
                            "§7đặt giá cho vật phẩm này."
                    )
            );
        }

        // =====================================================
        // QUAY LẠI
        // =====================================================

        gui.setItem(
                49,
                createItem(
                        Material.ARROW,
                        "§cQuay lại",
                        "§7Quay lại chi tiết đấu giá"
                )
        );
    }

    private static ItemStack createHistoryItem(
            BidHistory bid
    ) {

        OfflinePlayer bidder =
                Bukkit.getOfflinePlayer(
                        bid.getBidder()
                );

        String playerName =
                bidder.getName() != null
                        ? bidder.getName()
                        : "Không rõ";

        ItemStack item =
                new ItemStack(Material.PLAYER_HEAD);

        SkullMeta meta =
                (SkullMeta) item.getItemMeta();

        if (meta != null) {

            // Hiển thị đầu của người đấu giá
            meta.setOwningPlayer(bidder);

            meta.setDisplayName(
                    "§e§l" + playerName
            );

            meta.setLore(
                    List.of(
                            "§7Giá đặt: §a$"
                                    + formatMoney(
                                    bid.getAmount()
                            ),
                            "§7Thời gian: §f"
                                    + formatDate(
                                    bid.getTimestamp()
                            )
                    )
            );

            item.setItemMeta(meta);
        }

        return item;
    }

    private static ItemStack createItem(
            Material material,
            String name,
            String... lore
    ) {

        ItemStack item =
                new ItemStack(material);

        ItemMeta meta =
                item.getItemMeta();

        if (meta != null) {

            meta.setDisplayName(name);

            if (lore.length > 0) {
                meta.setLore(
                        List.of(lore)
                );
            }

            item.setItemMeta(meta);
        }

        return item;
    }

    private static String formatMoney(
            double amount
    ) {

        return String.format(
                "%,.0f",
                amount
        );
    }

    private static String formatDate(
            long millis
    ) {

        return new SimpleDateFormat(
                "HH:mm:ss dd/MM/yyyy"
        ).format(
                new Date(millis)
        );
    }
}