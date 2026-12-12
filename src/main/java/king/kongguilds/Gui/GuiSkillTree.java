package king.kongguilds.Gui;

import king.kongguilds.Manager.GuildSkillManager;
import king.kongguilds.Model.Guild;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.*;

public class GuiSkillTree {

    private static final int WIDTH = 9;
    private static final int HEIGHT = 5;

    /*
     * Camera của từng player
     */
    private static final Map<UUID, Point> CAMERA = new HashMap<>();


    // =========================================================
    // OPEN
    // =========================================================

    public static void open(Player player, Guild guild) {

        if (guild == null) {
            player.sendMessage("§cBạn không thuộc Guild.");
            return;
        }

        CAMERA.putIfAbsent(
                player.getUniqueId(),
                new Point(0, 0)
        );

        render(player, guild);
    }


    // =========================================================
    // CAMERA
    // =========================================================

    public static void move(
            Player player,
            Guild guild,
            int dx,
            int dy
    ) {

        Point camera = CAMERA.getOrDefault(
                player.getUniqueId(),
                new Point(0, 0)
        );

        CAMERA.put(
                player.getUniqueId(),
                new Point(
                        camera.x() + dx,
                        camera.y() + dy
                )
        );

        render(player, guild);
    }


    public static void resetCamera(
            Player player,
            Guild guild
    ) {

        CAMERA.put(
                player.getUniqueId(),
                new Point(0, 0)
        );

        render(player, guild);
    }


    // =========================================================
    // RENDER
    // =========================================================

    private static void render(
            Player player,
            Guild guild
    ) {

        Point camera = CAMERA.getOrDefault(
                player.getUniqueId(),
                new Point(0, 0)
        );

        Inventory gui = Bukkit.createInventory(
                new GUIHolder(GUIType.GUILD_SKILLS, 0),
                54,
                "§5§lGuild Skill Tree"
        );


        // =====================================================
        // HEADER
        // =====================================================

        gui.setItem(
                4,
                createItem(
                        Material.NETHER_STAR,
                        "§d§lĐIỂM CỐNG HIẾN",
                        "§7Tổng đóng góp: §f"
                                + guild.getTotalContribution(),

                        "§7Có thể dùng: §a"
                                + guild.getAvailableContribution(),

                        "§7Đã dùng: §e"
                                + guild.getSpentContribution()
                )
        );


        // =====================================================
        // CONNECTIONS
        // =====================================================

        FileConfiguration config =
                GuildSkillManager.getSkillTreeConfig();

        if (config != null) {

            List<Map<?, ?>> connections =
                    config.getMapList("connections");

            for (Map<?, ?> connection : connections) {

                Object fromObject =
                        connection.get("from");

                Object toObject =
                        connection.get("to");

                if (fromObject == null || toObject == null) {
                    continue;
                }

                String fromId =
                        String.valueOf(fromObject);

                String toId =
                        String.valueOf(toObject);


                GuildSkillManager.Skill fromSkill =
                        GuildSkillManager.get(fromId);

                GuildSkillManager.Skill toSkill =
                        GuildSkillManager.get(toId);


                if (fromSkill == null || toSkill == null) {
                    continue;
                }


                Point from = new Point(
                        fromSkill.getPositionX(),
                        fromSkill.getPositionY()
                );

                Point to = new Point(
                        toSkill.getPositionX(),
                        toSkill.getPositionY()
                );


                /*
                 * Skill phía trước đã được mở chưa?
                 *
                 * Ví dụ:
                 *
                 * war_attack Lv0
                 *       |
                 *       | model-1
                 *       v
                 * war_pve
                 *
                 * war_attack Lv1
                 *       |
                 *       | model-2
                 *       v
                 * war_pve
                 */
                boolean connected =
                        guild.getSkillLevel(fromId) > 0;


                renderLane(
                        gui,
                        from,
                        to,
                        camera,
                        connected
                );
            }
        }


        // =====================================================
        // SKILLS
        // =====================================================

        for (GuildSkillManager.Skill skill :
                GuildSkillManager.getSkills()) {

            int screenX =
                    skill.getPositionX()
                            - camera.x()
                            + 4;

            int screenY =
                    skill.getPositionY()
                            - camera.y()
                            + 2;


            if (screenX < 0 || screenX >= WIDTH) {
                continue;
            }

            if (screenY < 0 || screenY >= HEIGHT) {
                continue;
            }


            int slot =
                    screenY * WIDTH + screenX;


            gui.setItem(
                    slot,
                    createSkillItem(
                            guild,
                            skill
                    )
            );
        }


        // =====================================================
        // CAMERA CONTROL
        // =====================================================

        gui.setItem(
                47,
                createItem(
                        Material.ARROW,
                        "§e←"
                )
        );

        gui.setItem(
                48,
                createItem(
                        Material.ARROW,
                        "§e↑"
                )
        );

        gui.setItem(
                49,
                createItem(
                        Material.COMPASS,
                        "§b§lCAMERA",
                        "§7Click để đưa camera",
                        "§7về trung tâm"
                )
        );

        gui.setItem(
                50,
                createItem(
                        Material.ARROW,
                        "§e↓"
                )
        );

        gui.setItem(
                51,
                createItem(
                        Material.ARROW,
                        "§e→"
                )
        );


        // =====================================================
        // BACK
        // =====================================================

        gui.setItem(
                53,
                createItem(
                        Material.BARRIER,
                        "§cQuay về Guild"
                )
        );


        player.openInventory(gui);
    }


    // =========================================================
    // RENDER LANE
    // =========================================================

    private static void renderLane(
            Inventory gui,
            Point from,
            Point to,
            Point camera,
            boolean connected
    ) {

        int x = from.x();
        int y = from.y();

        int targetX = to.x();
        int targetY = to.y();


        int dx =
                Integer.compare(
                        targetX,
                        x
                );

        int dy =
                Integer.compare(
                        targetY,
                        y
                );


        /*
         * Nếu lệch ngang nhiều:
         *
         * ─────┐
         *      │
         *
         * Nếu lệch dọc nhiều:
         *
         * │
         * └────
         */

        if (
                Math.abs(targetX - x)
                        >=
                        Math.abs(targetY - y)
        ) {

            // =============================================
            // HORIZONTAL FIRST
            // =============================================

            while (x != targetX) {

                x += dx;

                if (x == targetX && y == targetY) {
                    break;
                }

                renderLaneSlot(
                        gui,
                        x,
                        y,
                        camera,
                        LineType.HORIZONTAL,
                        connected
                );
            }


            // =============================================
            // VERTICAL
            // =============================================

            while (y != targetY) {

                y += dy;

                if (x == targetX && y == targetY) {
                    break;
                }

                renderLaneSlot(
                        gui,
                        x,
                        y,
                        camera,
                        LineType.VERTICAL,
                        connected
                );
            }

        } else {

            // =============================================
            // VERTICAL FIRST
            // =============================================

            while (y != targetY) {

                y += dy;

                if (x == targetX && y == targetY) {
                    break;
                }

                renderLaneSlot(
                        gui,
                        x,
                        y,
                        camera,
                        LineType.VERTICAL,
                        connected
                );
            }


            // =============================================
            // HORIZONTAL
            // =============================================

            while (x != targetX) {

                x += dx;

                if (x == targetX && y == targetY) {
                    break;
                }

                renderLaneSlot(
                        gui,
                        x,
                        y,
                        camera,
                        LineType.HORIZONTAL,
                        connected
                );
            }
        }
    }


    // =========================================================
    // LANE SLOT
    // =========================================================

    private static void renderLaneSlot(
            Inventory gui,
            int worldX,
            int worldY,
            Point camera,
            LineType type,
            boolean connected
    ) {

        int screenX =
                worldX
                        - camera.x()
                        + 4;

        int screenY =
                worldY
                        - camera.y()
                        + 2;


        if (screenX < 0 || screenX >= WIDTH) {
            return;
        }

        if (screenY < 0 || screenY >= HEIGHT) {
            return;
        }


        int slot =
                screenY * WIDTH
                        + screenX;


        gui.setItem(
                slot,
                createLaneItem(
                        type,
                        connected
                )
        );
    }


    // =========================================================
    // LANE ITEM
    // =========================================================

    private static ItemStack createLaneItem(
            LineType type,
            boolean connected
    ) {

        FileConfiguration config =
                GuildSkillManager.getSkillTreeConfig();


        if (config == null) {
            return new ItemStack(Material.PAPER);
        }


        String path;


        if (type == LineType.HORIZONTAL) {
            path = "lane.horizontal";
        } else {
            path = "lane.vertical";
        }


        String materialName =
                config.getString(
                        path + ".material",
                        "PAPER"
                );


        /*
         * model-1 = chưa nối
         * model-2 = đã nối
         */
        int modelId =
                config.getInt(
                        path
                                + (
                                connected
                                        ? ".model-2"
                                        : ".model-1"
                        ),
                        connected
                                ? 10003
                                : 10001
                );


        Material material;

        try {

            material =
                    Material.valueOf(
                            materialName
                                    .toUpperCase(
                                            Locale.ROOT
                                    )
                    );

        } catch (IllegalArgumentException e) {

            material =
                    Material.PAPER;
        }


        ItemStack item =
                new ItemStack(material);


        ItemMeta meta =
                item.getItemMeta();


        if (meta != null) {

            meta.setCustomModelData(
                    modelId
            );

            meta.setDisplayName(" ");

            item.setItemMeta(meta);
        }


        return item;
    }


    // =========================================================
    // SKILL ITEM
    // =========================================================

    private static ItemStack createSkillItem(
            Guild guild,
            GuildSkillManager.Skill skill
    ) {

        int level =
                guild.getSkillLevel(
                        skill.getId()
                );


        boolean max =
                level >= skill.getMaxLevel();


        long cost =
                GuildSkillManager.getUpgradeCost(
                        guild,
                        skill.getId()
                );


        boolean canUpgrade =
                GuildSkillManager.canUpgrade(
                        guild,
                        skill.getId()
                );


        Material material =
                switch (skill.getBranch().toUpperCase(Locale.ROOT)) {

                    case "WAR" ->
                            Material.IRON_SWORD;

                    case "FORTRESS" ->
                            Material.SHIELD;

                    case "ARCANE" ->
                            Material.EMERALD;

                    case "DEVELOPMENT" ->
                            Material.EXPERIENCE_BOTTLE;

                    default ->
                            Material.PAPER;
                };


        String current =
                formatValue(
                        skill,
                        level
                );


        String next =
                formatValue(
                        skill,
                        Math.min(
                                level + 1,
                                skill.getMaxLevel()
                        )
                );


        List<String> lore =
                new ArrayList<>();


        lore.add(" ");

        lore.add(
                "§7Cấp: §f"
                        + level
                        + " §8/ §f"
                        + skill.getMaxLevel()
        );


        lore.add(
                "§7Hiện tại: §a"
                        + current
        );


        if (max) {

            lore.add(" ");

            lore.add(
                    "§6§lĐÃ ĐẠT CẤP TỐI ĐA"
            );

        } else {

            lore.add(
                    "§7Cấp kế: §e"
                            + next
            );

            lore.add(
                    "§7Chi phí: §6"
                            + cost
                            + " điểm"
            );


            lore.add(" ");


            if (
                    guild.getLevel()
                            <
                            skill.getRequiredGuildLevel()
            ) {

                lore.add(
                        "§cCần Guild Level "
                                + skill.getRequiredGuildLevel()
                );

            } else if (
                    skill.getPrerequisite() != null
                            &&
                            guild.getSkillLevel(
                                    skill.getPrerequisite()
                            ) <= 0
            ) {

                GuildSkillManager.Skill req =
                        GuildSkillManager.get(
                                skill.getPrerequisite()
                        );


                lore.add(
                        "§cCần mở khóa: §f"
                                +
                                (
                                        req != null
                                                ? req.getName()
                                                : skill.getPrerequisite()
                                )
                );

            } else if (
                    guild.getAvailableContribution()
                            <
                            cost
            ) {

                lore.add(
                        "§cKhông đủ điểm cống hiến"
                );

            } else if (!canUpgrade) {

                lore.add(
                        "§cChưa đủ điều kiện"
                );

            } else {

                lore.add(
                        "§aClick để nâng cấp"
                );
            }
        }


        ItemStack item =
                createItem(
                        material,
                        skill.getName(),
                        lore.toArray(
                                new String[0]
                        )
                );


        ItemMeta meta =
                item.getItemMeta();


        if (meta != null) {

            meta.getPersistentDataContainer()
                    .set(
                            new org.bukkit.NamespacedKey(
                                    king.kongguilds.Main.getInstance(),
                                    "guild_skill"
                            ),
                            PersistentDataType.STRING,
                            skill.getId()
                    );


            item.setItemMeta(meta);
        }


        return item;
    }


    // =========================================================
    // FORMAT VALUE
    // =========================================================

    private static String formatValue(
            GuildSkillManager.Skill skill,
            int level
    ) {

        double value =
                skill.getPerLevel()
                        * level;


        if (skill.isPercent()) {

            return String.format(
                    Locale.US,
                    "+%.2f%%",
                    value
            );
        }


        if (
                Math.abs(
                        value
                                -
                                Math.rint(value)
                )
                        < 0.0001
        ) {

            return "+"
                    + (long) value;
        }


        return String.format(
                Locale.US,
                "+%.2f",
                value
        );
    }


    // =========================================================
    // GENERIC ITEM
    // =========================================================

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
                        Arrays.asList(lore)
                );
            }


            item.setItemMeta(meta);
        }


        return item;
    }


    // =========================================================
    // ENUM / RECORD
    // =========================================================

    private enum LineType {
        HORIZONTAL,
        VERTICAL
    }


    public record Point(
            int x,
            int y
    ) {
    }
}