package king.kongguilds.Model;

import java.util.UUID;

public class BidHistory {

    private final UUID bidder;
    private final double amount;
    private final long timestamp;

    public BidHistory(
            UUID bidder,
            double amount,
            long timestamp
    ) {
        this.bidder = bidder;
        this.amount = amount;
        this.timestamp = timestamp;
    }

    public UUID getBidder() {
        return bidder;
    }

    public double getAmount() {
        return amount;
    }

    public long getTimestamp() {
        return timestamp;
    }
}