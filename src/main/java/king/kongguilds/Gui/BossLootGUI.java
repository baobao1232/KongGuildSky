package king.kongguilds.Gui;

import king.kongguilds.Manager.BossLootManager;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

public class BossLootGUI {

    public static final String TITLE =
            "§6§lBOSS LOOT";

    private final BossLootManager manager;

    public BossLootGUI(BossLootManager manager) {
        this.manager = manager;
    }

    // =========================================================
    // OPEN
    // =========================================================

    public void open(Player player) {

        if (!manager.isActive()) {
            return;
        }

        BossLootHolder holder =
                new BossLootHolder();

        Inventory inventory =
                Bukkit.createInventory(
                        holder,
                        27,
                        TITLE
                );

        holder.inventory = inventory;

        updateInventory(
                inventory,
                player
        );

        player.openInventory(inventory);
    }

    // =========================================================
    // UPDATE ALL
    // =========================================================

    public void updateAll() {

        if (!manager.isActive()) {
            return;
        }

        for (UUID uuid :
                manager.getEligiblePlayers()) {

            Player player =
                    Bukkit.getPlayer(uuid);

            if (player == null) {
                continue;
            }

            if (!isOpen(player)) {
                open(player);
            } else {
                update(player);
            }
        }
    }

    // =========================================================
    // UPDATE PLAYER
    // =========================================================

    public void update(Player player) {

        if (!isOpen(player)) {
            return;
        }

        Inventory inventory =
                player.getOpenInventory()
                        .getTopInventory();

        if (!(inventory.getHolder()
                instanceof BossLootHolder)) {
            return;
        }

        updateInventory(
                inventory,
                player
        );
    }

    // =========================================================
    // BUILD GUI
    // =========================================================

    private void updateInventory(
            Inventory inventory,
            Player player
    ) {

        inventory.clear();

        // =====================================================
        // BACKGROUND
        // =====================================================

        ItemStack background =
                createItem(
                        Material.GRAY_STAINED_GLASS_PANE,
                        " "
                );

        for (int i = 0;
             i < inventory.getSize();
             i++) {

            inventory.setItem(
                    i,
                    background
            );
        }

        // =====================================================
        // PARTICIPANTS
        // SLOT 0 -> 8
        // =====================================================

        List<UUID> participants =
                new ArrayList<>(
                        manager.getCurrentParticipants()
                );

        int slot = 0;

        for (UUID uuid : participants) {

            if (slot >= 9) {
                break;
            }

            Player participant =
                    Bukkit.getPlayer(uuid);

            if (participant == null) {
                continue;
            }

            inventory.setItem(
                    slot,
                    createPlayerHead(participant)
            );

            slot++;
        }

        // =====================================================
        // CURRENT ITEM
        // SLOT 13
        // =====================================================

        ItemStack current =
                manager.getCurrentItem();

        if (current != null) {

            ItemStack display =
                    current.clone();

            ItemMeta meta =
                    display.getItemMeta();

            if (meta != null) {

                meta.setDisplayName(
                        "§e§lITEM ĐANG LOOT"
                );

                meta.setLore(Arrays.asList(
                        "",
                        "§fItem: §a"
                                + getItemName(current),

                        "§fSố lượng: §e"
                                + current.getAmount(),

                        "",

                        "§fRandom sau: §e"
                                + manager.getRemainingSeconds()
                                + " giây",

                        "",

                        "§7Chọn tham gia hoặc",
                        "§7bỏ quyền cho lượt này."
                ));

                display.setItemMeta(meta);
            }

            inventory.setItem(
                    13,
                    display
            );
        }

        // =====================================================
        // JOIN / LEAVE
        // SLOT 11
        // =====================================================

        boolean joined =
                manager
                        .getCurrentParticipants()
                        .contains(
                                player.getUniqueId()
                        );

        if (joined) {

            inventory.setItem(
                    11,
                    createItem(
                            Material.LIME_WOOL,
                            "§a§lĐANG THAM GIA",

                            "",

                            "§fBạn đang tham gia",
                            "§froll item này.",

                            "",

                            "§7Click để §cBỎ QUYỀN"
                    )
            );

        } else {

            inventory.setItem(
                    11,
                    createItem(
                            Material.RED_WOOL,
                            "§c§lĐÃ BỎ QUYỀN",

                            "",

                            "§fBạn không tham gia",
                            "§froll item này.",

                            "",

                            "§7Click để §aTHAM GIA"
                    )
            );
        }

        // =====================================================
        // PARTICIPANT COUNT
        // SLOT 15
        // =====================================================

        inventory.setItem(
                15,
                createItem(
                        Material.PLAYER_HEAD,
                        "§e§lNGƯỜI THAM GIA",

                        "",

                        "§fSố người: §e"
                                + manager
                                .getCurrentParticipants()
                                .size(),

                        "",

                        "§7Mỗi item sẽ đăng ký lại."
                )
        );

        // =====================================================
        // TIMER
        // SLOT 22
        // =====================================================

        inventory.setItem(
                22,
                createItem(
                        Material.CLOCK,
                        "§6§lTHỜI GIAN",

                        "",

                        "§fCòn lại: §e"
                                + manager.getRemainingSeconds()
                                + " giây"
                )
        );
    }

    // =========================================================
    // PLAYER HEAD
    // =========================================================

    private ItemStack createPlayerHead(
            Player player
    ) {

        ItemStack head =
                new ItemStack(
                        Material.PLAYER_HEAD
                );

        SkullMeta meta =
                (SkullMeta) head.getItemMeta();

        if (meta != null) {

            meta.setOwningPlayer(player);

            meta.setDisplayName(
                    "§e§l" + player.getName()
            );

            meta.setLore(Arrays.asList(
                    "",
                    "§a✓ §fĐang tham gia loot",
                    "",
                    "§7Người chơi có quyền",
                    "§7nhận item này."
            ));

            head.setItemMeta(meta);
        }

        return head;
    }

    // =========================================================
    // CLOSE ALL
    // =========================================================

    public void closeAll() {

        for (UUID uuid :
                manager.getEligiblePlayers()) {

            Player player =
                    Bukkit.getPlayer(uuid);

            if (player == null) {
                continue;
            }

            if (isOpen(player)) {
                player.closeInventory();
            }
        }
    }

    // =========================================================
    // CHECK GUI
    // =========================================================

    public boolean isOpen(Player player) {

        Inventory inventory =
                player.getOpenInventory()
                        .getTopInventory();

        return inventory.getHolder()
                instanceof BossLootHolder;
    }

    // =========================================================
    // CREATE ITEM
    // =========================================================

    private ItemStack createItem(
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
                        Arrays.asList(lore)
                );
            }

            item.setItemMeta(meta);
        }

        return item;
    }

    // =========================================================
    // ITEM NAME
    // =========================================================

    private String getItemName(
            ItemStack item
    ) {

        if (item.hasItemMeta()
                && item.getItemMeta()
                .hasDisplayName()) {

            return item.getItemMeta()
                    .getDisplayName();
        }

        return item.getType().name();
    }

    // =========================================================
    // HOLDER
    // =========================================================

    public static class BossLootHolder
            implements InventoryHolder {

        private Inventory inventory;

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }
}