package king.kongguilds.Listener;

import io.lumine.mythic.bukkit.events.MythicMobDeathEvent;
import king.kongguilds.Config.GuildConfig;
import king.kongguilds.Main;
import king.kongguilds.Manager.AuctionManager;
import king.kongguilds.Manager.BossLootManager;
import king.kongguilds.Manager.GuildManager;
import king.kongguilds.Model.Guild;
import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class MythicMobDropListener implements Listener {

    /*
     * Bán kính World Boss.
     *
     * Guild Boss KHÔNG sử dụng radius.
     */
    private static final double BOSS_RADIUS = 50.0;

    @EventHandler(
            priority = EventPriority.HIGHEST,
            ignoreCancelled = true
    )
    public void onMythicMobDeath(
            MythicMobDeathEvent event
    ) {

        LivingEntity killerEntity =
                event.getKiller();

        if (!(killerEntity instanceof Player killer)) {
            return;
        }

        String internalName =
                event.getMobType().getInternalName();

        List<ItemStack> drops =
                new ArrayList<>(event.getDrops());

        if (drops.isEmpty()) {
            return;
        }

        // =====================================================
        // WORLD BOSS
        // =====================================================

        if (GuildConfig.isWorldBoss(internalName)) {

            event.getDrops().clear();

            BossLootManager manager =
                    Main.getInstance().getBossLootManager();

            if (manager == null) {

                Main.getInstance().getLogger().warning(
                        "BossLootManager chưa được khởi tạo!"
                );

                event.getDrops().addAll(drops);
                return;
            }

            /*
             * World Boss:
             *
             * Giữ nguyên hệ thống Roll Loot.
             *
             * Player trong bán kính 50 block
             * được tham gia roll.
             */
            List<Player> eligiblePlayers =
                    getPlayersInRadius(
                            (LivingEntity) event.getEntity(),
                            BOSS_RADIUS
                    );

            if (eligiblePlayers.isEmpty()) {
                return;
            }

            manager.startLoot(
                    drops,
                    eligiblePlayers
            );

            for (Player player : eligiblePlayers) {

                player.sendMessage(
                        "§6§lWORLD BOSS §8» §f"
                                + internalName
                                + " §7đã bị tiêu diệt!"
                );
            }

            return;
        }

        // =====================================================
        // GUILD BOSS
        // =====================================================

        if (GuildConfig.isGuildBoss(internalName)) {

            GuildManager guildManager =
                    Main.getInstance().getGuildManager();

            Guild killerGuild =
                    guildManager.getPlayerGuild(killer);

            /*
             * Người giết phải thuộc Guild.
             */
            if (killerGuild == null) {

                killer.sendMessage(
                        "§c§lGUILD BOSS §8» §f"
                                + "Bạn không thuộc guild nào."
                );

                /*
                 * Không clear drops.
                 */
                return;
            }

            AuctionManager auctionManager =
                    Main.getInstance().getAuctionManager();

            if (auctionManager == null) {

                Main.getInstance().getLogger().warning(
                        "AuctionManager chưa được khởi tạo!"
                );

                return;
            }

            if (!auctionManager.isEconomyReady()) {

                Main.getInstance().getLogger().warning(
                        "Economy chưa sẵn sàng!"
                );

                killer.sendMessage(
                        "§c§lGUILD BOSS §8» §f"
                                + "Hệ thống đấu giá chưa sẵn sàng."
                );

                return;
            }

            /*
             * =================================================
             * GUILD BOSS AUCTION
             * =================================================
             *
             * Không kiểm tra khoảng cách.
             *
             * Tất cả member của Guild đều có thể
             * tham gia đấu giá sau khi boss chết.
             */

            auctionManager.createAuctions(
                    killerGuild,
                    drops
            );

            /*
             * Chỉ xóa drop của MythicMobs
             * sau khi đã đưa loot vào Auction.
             */
            event.getDrops().clear();

            /*
             * Thông báo toàn bộ Guild.
             */
            for (UUID uuid :
                    killerGuild.getMembers().keySet()) {

                Player player =
                        Bukkit.getPlayer(uuid);

                if (player == null) {
                    continue;
                }

                player.sendMessage(
                        "§6§lGUILD BOSS §8» §f"
                                + internalName
                                + " §7đã bị tiêu diệt!"
                );

                player.sendMessage(
                        "§eLoot boss đã được đưa vào "
                                + "§6đấu giá!"
                );

                player.sendMessage(
                        "§7Mở §e/guilds auction §7để xem."
                );
            }

            return;
        }

        // =====================================================
        // MOB THƯỜNG
        // =====================================================

        event.getDrops().clear();

        for (ItemStack item : drops) {

            if (item == null ||
                    item.getType().isAir()) {
                continue;
            }

            ItemStack giveItem =
                    item.clone();

            int amountBefore =
                    giveItem.getAmount();

            Map<Integer, ItemStack> leftovers =
                    killer.getInventory().addItem(
                            giveItem
                    );

            int leftoverAmount = 0;

            for (ItemStack leftover :
                    leftovers.values()) {

                if (leftover != null) {

                    leftoverAmount +=
                            leftover.getAmount();
                }
            }

            int addedAmount =
                    amountBefore - leftoverAmount;

            String itemName;

            if (item.hasItemMeta()
                    && item.getItemMeta()
                    .hasDisplayName()) {

                itemName =
                        item.getItemMeta()
                                .getDisplayName();

            } else {

                itemName =
                        item.getType().name();
            }

            // -------------------------------------------------
            // Nhận item
            // -------------------------------------------------

            if (addedAmount > 0) {

                killer.sendMessage(
                        "§a+§f"
                                + addedAmount
                                + " §7"
                                + itemName
                );
            }

            // -------------------------------------------------
            // Inventory đầy
            // -------------------------------------------------

            if (leftoverAmount > 0) {

                for (ItemStack leftover :
                        leftovers.values()) {

                    if (leftover == null
                            || leftover.getType().isAir()) {
                        continue;
                    }

                    killer.getWorld()
                            .dropItemNaturally(
                                    killer.getLocation(),
                                    leftover
                            );
                }

                killer.sendMessage(
                        "§cInventory đầy! §f"
                                + leftoverAmount
                                + "x "
                                + itemName
                                + " §cđã rơi xuống đất."
                );
            }
        }
    }

    // =========================================================
    // WORLD BOSS
    // =========================================================

    private List<Player> getPlayersInRadius(
            LivingEntity boss,
            double radius
    ) {

        List<Player> players =
                new ArrayList<>();

        double radiusSquared =
                radius * radius;

        for (Entity entity :
                boss.getNearbyEntities(
                        radius,
                        radius,
                        radius
                )) {

            if (!(entity instanceof Player player)) {
                continue;
            }

            if (!player.isOnline()) {
                continue;
            }

            if (player.getLocation()
                    .distanceSquared(
                            boss.getLocation()
                    ) > radiusSquared) {
                continue;
            }

            players.add(player);
        }

        return players;
    }
}