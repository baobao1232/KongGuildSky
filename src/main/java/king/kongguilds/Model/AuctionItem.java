package king.kongguilds.Model;

import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class AuctionItem {

    private final String id;
    private final String guildName;
    private final ItemStack item;

    private final long endTime;

    private double highestBid;
    private UUID highestBidder;

    /*
     * Tổng số tiền mỗi player đang bị giữ
     * trong phiên đấu giá này.
     *
     * Ví dụ:
     *
     * A đấu 100
     * A đấu tiếp 300
     *
     * A đã bị giữ tổng cộng 400.
     */
    private final Map<UUID, Double> heldMoney =
            new HashMap<>();

    /*
     * Lịch sử tất cả các lần đấu giá.
     *
     * Ví dụ:
     *
     * A -> 100
     * B -> 200
     * A -> 300
     * C -> 500
     */
    private final List<BidHistory> history =
            new ArrayList<>();

    public AuctionItem(
            String id,
            String guildName,
            ItemStack item,
            long durationMillis
    ) {
        this.id = id;
        this.guildName = guildName;
        this.item = item.clone();

        this.endTime =
                System.currentTimeMillis()
                        + durationMillis;

        this.highestBid = 0;
        this.highestBidder = null;
    }

    // =========================
    // BASIC
    // =========================

    public String getId() {
        return id;
    }

    public String getGuildName() {
        return guildName;
    }

    public ItemStack getItem() {
        return item.clone();
    }

    // =========================
    // TIME
    // =========================

    public long getEndTime() {
        return endTime;
    }

    public long getRemainingMillis() {

        return Math.max(
                0,
                endTime - System.currentTimeMillis()
        );
    }

    public boolean isExpired() {

        return System.currentTimeMillis()
                >= endTime;
    }

    // =========================
    // HIGHEST BID
    // =========================

    public double getHighestBid() {
        return highestBid;
    }

    public UUID getHighestBidder() {
        return highestBidder;
    }

    public void setHighestBid(
            double amount,
            UUID bidder
    ) {
        this.highestBid = amount;
        this.highestBidder = bidder;
    }

    // =========================
    // HELD MONEY
    // =========================

    public Map<UUID, Double> getHeldMoney() {
        return heldMoney;
    }

    public double getPlayerHeldMoney(
            UUID uuid
    ) {

        return heldMoney.getOrDefault(
                uuid,
                0.0
        );
    }

    public void addHeldMoney(
            UUID uuid,
            double amount
    ) {

        heldMoney.merge(
                uuid,
                amount,
                Double::sum
        );
    }

    // =========================
    // BID HISTORY
    // =========================

    public void addHistory(
            UUID bidder,
            double amount
    ) {

        history.add(
                new BidHistory(
                        bidder,
                        amount,
                        System.currentTimeMillis()
                )
        );
    }

    public List<BidHistory> getHistory() {

        return Collections.unmodifiableList(
                history
        );
    }
}