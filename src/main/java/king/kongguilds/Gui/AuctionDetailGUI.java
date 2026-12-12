package king.kongguilds.Gui;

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
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

public class AuctionDetailGUI {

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
                        GUIType.AUCTION_DETAIL,
                        0
                ),
                27,
                "§6§lChi tiết đấu giá"
        );

        render(gui, auction);

        player.openInventory(gui);

        // =====================================================
        // REFRESH MỖI GIÂY
        // =====================================================

        BukkitTask task = Bukkit.getScheduler().runTaskTimer(
                Main.getInstance(),
                () -> {

                    if (!player.isOnline()
                            || player.getOpenInventory()
                            .getTopInventory() != gui) {

                        return;
                    }

                    AuctionItem current =
                            Main.getInstance()
                                    .getAuctionManager()
                                    .getAuction(auction.getId());

                    if (current == null) {
                        player.closeInventory();
                        return;
                    }

                    render(gui, current);

                },
                20L,
                20L
        );
    }

    private static void render(
            Inventory gui,
            AuctionItem auction
    ) {

        // =====================================================
        // XÓA SLOT ĐỘNG
        // =====================================================

        gui.setItem(10, null);
        gui.setItem(11, null);
        gui.setItem(13, null);
        gui.setItem(15, null);
        gui.setItem(17, null);
        gui.setItem(22, null);

        // =====================================================
        // ITEM ĐẤU GIÁ
        // =====================================================

        ItemStack item =
                auction.getItem().clone();

        ItemMeta meta =
                item.getItemMeta();

        if (meta != null) {

            // =========================
            // LƯU AUCTION ID
            // =========================

            NamespacedKey key =
                    new NamespacedKey(
                            Main.getInstance(),
                            "auction_id"
                    );

            meta.getPersistentDataContainer().set(
                    key,
                    PersistentDataType.STRING,
                    auction.getId()
            );

            // =========================
            // LORE
            // =========================

            List<String> lore =
                    meta.hasLore()
                            ? new ArrayList<>(meta.getLore())
                            : new ArrayList<>();

            lore.add(" ");
            lore.add("§6§lTHÔNG TIN ĐẤU GIÁ");

            lore.add(
                    "§7Giá hiện tại: §e$"
                            + formatMoney(
                            auction.getHighestBid()
                    )
            );

            if (auction.getHighestBidder() != null) {

                OfflinePlayer bidder =
                        Bukkit.getOfflinePlayer(
                                auction.getHighestBidder()
                        );

                lore.add(
                        "§7Người giữ giá: §a"
                                + (
                                bidder.getName() != null
                                        ? bidder.getName()
                                        : "Không rõ"
                        )
                );

            } else {

                lore.add(
                        "§7Người giữ giá: §cChưa có"
                );
            }

            lore.add(
                    "§7Còn lại: §e"
                            + formatTime(
                            auction.getRemainingMillis()
                    )
            );

            lore.add(
                    "§7Kết thúc: §e"
                            + formatDate(
                            auction.getEndTime()
                    )
            );

            meta.setLore(lore);

            item.setItemMeta(meta);
        }

        gui.setItem(13, item);

        // =====================================================
        // GIÁ HIỆN TẠI
        // =====================================================

        double current =
                auction.getHighestBid();

        // =====================================================
        // +100
        // =====================================================

        double bid100 =
                current <= 0
                        ? 100
                        : current + 100;

        gui.setItem(
                10,
                createItem(
                        Material.GOLD_NUGGET,
                        "§e§l+$100",
                        "§7Giá đặt: §a$"
                                + formatMoney(bid100),
                        " ",
                        "§eClick để đặt giá"
                )
        );

        // =====================================================
        // +500
        // =====================================================

        double bid500 =
                current <= 0
                        ? 500
                        : current + 500;

        gui.setItem(
                11,
                createItem(
                        Material.GOLD_INGOT,
                        "§6§l+$500",
                        "§7Giá đặt: §a$"
                                + formatMoney(bid500),
                        " ",
                        "§eClick để đặt giá"
                )
        );

        // =====================================================
        // +1000
        // =====================================================

        double bid1000 =
                current <= 0
                        ? 1000
                        : current + 1000;

        gui.setItem(
                15,
                createItem(
                        Material.GOLD_BLOCK,
                        "§6§l+$1,000",
                        "§7Giá đặt: §a$"
                                + formatMoney(bid1000),
                        " ",
                        "§eClick để đặt giá"
                )
        );

        // =====================================================
        // LỊCH SỬ
        // =====================================================

        gui.setItem(
                17,
                createItem(
                        Material.BOOK,
                        "§e§lLỊCH SỬ ĐẤU GIÁ",
                        "§7Xem lịch sử những người",
                        "§7đã tham gia đấu giá.",
                        " ",
                        "§eClick để xem"
                )
        );

        // =====================================================
        // QUAY LẠI
        // =====================================================

        gui.setItem(
                22,
                createItem(
                        Material.ARROW,
                        "§cQuay lại"
                )
        );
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

    private static String formatTime(
            long millis
    ) {

        long seconds =
                Math.max(
                        0,
                        millis / 1000
                );

        long hours =
                seconds / 3600;

        seconds %= 3600;

        long minutes =
                seconds / 60;

        seconds %= 60;

        if (hours > 0) {

            return hours + "h "
                    + minutes + "m "
                    + seconds + "s";
        }

        return minutes + "m "
                + seconds + "s";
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