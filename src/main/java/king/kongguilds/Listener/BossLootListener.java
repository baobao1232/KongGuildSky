package king.kongguilds.Listener;

import king.kongguilds.Gui.BossLootGUI;
import king.kongguilds.Manager.BossLootManager;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;

public class BossLootListener implements Listener {

    private final BossLootManager manager;

    public BossLootListener(
            BossLootManager manager
    ) {
        this.manager = manager;
    }

    // =========================================================
    // CLICK
    // =========================================================

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onClick(
            InventoryClickEvent event
    ) {

        if (!(event.getWhoClicked()
                instanceof Player player)) {
            return;
        }

        if (!manager.isActive()) {
            return;
        }

        if (!(event.getView()
                .getTopInventory()
                .getHolder()
                instanceof BossLootGUI.BossLootHolder)) {
            return;
        }

        event.setCancelled(true);

        /*
         * Chỉ xử lý slot ở GUI phía trên.
         */
        if (event.getRawSlot() < 0
                || event.getRawSlot()
                >= event.getView()
                .getTopInventory()
                .getSize()) {
            return;
        }

        /*
         * Nút THAM GIA / BỎ QUYỀN
         */
        if (event.getRawSlot() == 11) {

            if (manager
                    .getCurrentParticipants()
                    .contains(
                            player.getUniqueId()
                    )) {

                manager.leaveCurrentRound(player);

            } else {

                manager.joinCurrentRound(player);
            }
        }
    }

    // =========================================================
    // DRAG
    // =========================================================

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDrag(
            InventoryDragEvent event
    ) {

        if (!(event.getWhoClicked()
                instanceof Player)) {
            return;
        }

        if (!(event.getView()
                .getTopInventory()
                .getHolder()
                instanceof BossLootGUI.BossLootHolder)) {
            return;
        }

        event.setCancelled(true);
    }
}
