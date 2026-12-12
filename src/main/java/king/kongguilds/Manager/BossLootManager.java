package king.kongguilds.Manager;

import king.kongguilds.Gui.BossLootGUI;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

public class BossLootManager {

    private static final int ROUND_SECONDS = 15;

    private final JavaPlugin plugin;
    private final BossLootGUI gui;

    /*
     * Những người có quyền tham gia boss loot.
     *
     * Danh sách này tồn tại xuyên suốt boss.
     */
    private final Set<UUID> eligiblePlayers = new HashSet<>();

    /*
     * Người tham gia ở LƯỢT ITEM HIỆN TẠI.
     *
     * Sang item mới sẽ reset.
     */
    private final Set<UUID> currentParticipants = new HashSet<>();

    /*
     * Danh sách loot của boss.
     */
    private final List<ItemStack> lootItems = new ArrayList<>();

    private ItemStack currentItem;

    private int remainingSeconds;

    private boolean active;

    private BukkitTask roundTask;

    public BossLootManager(JavaPlugin plugin) {
        this.plugin = plugin;
        this.gui = new BossLootGUI(this);
    }

    // =========================================================
    // START
    // =========================================================

    public void startLoot(
            List<ItemStack> drops,
            Collection<Player> players
    ) {

        if (active) {
            plugin.getLogger().warning(
                    "BossLootManager đang có loot session!"
            );
            return;
        }

        if (drops == null || drops.isEmpty()) {
            return;
        }

        if (players == null || players.isEmpty()) {
            return;
        }

        lootItems.clear();
        eligiblePlayers.clear();
        currentParticipants.clear();

        for (ItemStack item : drops) {

            if (item == null || item.getType().isAir()) {
                continue;
            }

            lootItems.add(item.clone());
        }

        for (Player player : players) {

            if (player == null) {
                continue;
            }

            eligiblePlayers.add(player.getUniqueId());
        }

        if (lootItems.isEmpty() || eligiblePlayers.isEmpty()) {
            return;
        }

        active = true;

        startNextRound();
    }

    // =========================================================
    // NEXT ITEM
    // =========================================================

    public void startNextRound() {

        if (!active) {
            return;
        }

        if (lootItems.isEmpty()) {
            finishLoot();
            return;
        }

        /*
         * Reset quyền tham gia cho ITEM MỚI.
         *
         * Tất cả người đủ điều kiện lại được tham gia.
         */
        currentParticipants.clear();
        currentParticipants.addAll(eligiblePlayers);

        /*
         * Lấy item theo thứ tự.
         */
        currentItem = lootItems.remove(0);

        remainingSeconds = ROUND_SECONDS;

        gui.updateAll();

        if (roundTask != null) {
            roundTask.cancel();
        }

        roundTask = new BukkitRunnable() {

            @Override
            public void run() {

                if (!active) {
                    cancel();
                    return;
                }

                remainingSeconds--;

                gui.updateAll();

                if (remainingSeconds <= 0) {

                    cancel();

                    rollCurrentItem();
                }
            }

        }.runTaskTimer(
                plugin,
                20L,
                20L
        );
    }

    // =========================================================
    // ROLL
    // =========================================================

    public void rollCurrentItem() {

        if (!active || currentItem == null) {
            return;
        }

        /*
         * Người offline không được random.
         */
        currentParticipants.removeIf(
                uuid -> Bukkit.getPlayer(uuid) == null
        );

        /*
         * Không có người tham gia.
         */
        if (currentParticipants.isEmpty()) {

            Bukkit.broadcastMessage(
                    "§6§lBOSS LOOT §8» §cKhông có người tham gia nhận §f"
                            + getItemName(currentItem)
            );

            currentItem = null;

            startNextRound();

            return;
        }

        /*
         * Random người thắng.
         */
        List<UUID> pool =
                new ArrayList<>(currentParticipants);

        UUID winnerUUID =
                pool.get(
                        ThreadLocalRandom.current()
                                .nextInt(pool.size())
                );

        Player winner =
                Bukkit.getPlayer(winnerUUID);

        if (winner == null) {

            currentParticipants.remove(winnerUUID);

            rollCurrentItem();

            return;
        }

        /*
         * Trao item.
         */
        ItemStack reward = currentItem.clone();

        Map<Integer, ItemStack> leftovers =
                winner.getInventory().addItem(reward);

        /*
         * Nếu túi đầy thì phần dư rơi tại người thắng.
         */
        if (!leftovers.isEmpty()) {

            for (ItemStack leftover : leftovers.values()) {

                if (leftover == null
                        || leftover.getType().isAir()) {
                    continue;
                }

                winner.getWorld().dropItemNaturally(
                        winner.getLocation(),
                        leftover
                );
            }

            winner.sendMessage(
                    "§c§lBOSS LOOT §8» §cTúi đồ đầy, "
                            + "phần item còn lại đã rơi dưới đất."
            );
        }

        String itemName =
                getItemName(currentItem);

        Bukkit.broadcastMessage(
                "§6§lBOSS LOOT §8» §e"
                        + winner.getName()
                        + " §fđã nhận §a"
                        + currentItem.getAmount()
                        + "x §f"
                        + itemName
        );

        winner.sendMessage(
                "§a§l+ LOOT §8» §f"
                        + currentItem.getAmount()
                        + "x "
                        + itemName
        );

        /*
         * QUAN TRỌNG:
         *
         * Không remove winner khỏi eligiblePlayers.
         *
         * Không remove winner khỏi boss loot.
         *
         * Sang item sau vẫn được tham gia.
         */

        currentItem = null;

        startNextRound();
    }

    // =========================================================
    // JOIN
    // =========================================================

    public void joinCurrentRound(Player player) {

        if (!active) {
            return;
        }

        UUID uuid = player.getUniqueId();

        if (!eligiblePlayers.contains(uuid)) {

            player.sendMessage(
                    "§c§lBOSS LOOT §8» "
                            + "§cBạn không có quyền tham gia."
            );

            return;
        }

        currentParticipants.add(uuid);

        player.sendMessage(
                "§a§lBOSS LOOT §8» "
                        + "§fBạn đã §aTHAM GIA §fitem này."
        );

        gui.update(player);
    }

    // =========================================================
    // LEAVE
    // =========================================================

    public void leaveCurrentRound(Player player) {

        if (!active) {
            return;
        }

        /*
         * Chỉ bỏ quyền ở item hiện tại.
         */
        currentParticipants.remove(
                player.getUniqueId()
        );

        player.sendMessage(
                "§c§lBOSS LOOT §8» "
                        + "§fBạn đã §cBỎ QUYỀN §fitem này."
        );

        gui.update(player);
    }

    // =========================================================
    // FINISH
    // =========================================================

    private void finishLoot() {

        active = false;

        if (roundTask != null) {
            roundTask.cancel();
            roundTask = null;
        }

        currentItem = null;

        gui.closeAll();

        eligiblePlayers.clear();
        currentParticipants.clear();
        lootItems.clear();

        Bukkit.broadcastMessage(
                "§6§lBOSS LOOT §8» "
                        + "§aĐã phân phát xong toàn bộ loot!"
        );
    }

    // =========================================================
    // CANCEL
    // =========================================================

    public void cancelLoot() {

        if (!active) {
            return;
        }

        active = false;

        if (roundTask != null) {
            roundTask.cancel();
            roundTask = null;
        }

        currentItem = null;

        gui.closeAll();

        eligiblePlayers.clear();
        currentParticipants.clear();
        lootItems.clear();
    }

    // =========================================================
    // UTILITY
    // =========================================================

    private String getItemName(ItemStack item) {

        if (item == null) {
            return "Unknown Item";
        }

        if (item.hasItemMeta()
                && item.getItemMeta().hasDisplayName()) {

            return item.getItemMeta().getDisplayName();
        }

        return item.getType().name();
    }

    // =========================================================
    // GETTERS
    // =========================================================

    public JavaPlugin getPlugin() {
        return plugin;
    }

    public BossLootGUI getGui() {
        return gui;
    }

    public boolean isActive() {
        return active;
    }

    public ItemStack getCurrentItem() {
        return currentItem == null
                ? null
                : currentItem.clone();
    }

    public int getRemainingSeconds() {
        return remainingSeconds;
    }

    public Set<UUID> getEligiblePlayers() {
        return Collections.unmodifiableSet(
                eligiblePlayers
        );
    }

    public Set<UUID> getCurrentParticipants() {
        return Collections.unmodifiableSet(
                currentParticipants
        );
    }
}