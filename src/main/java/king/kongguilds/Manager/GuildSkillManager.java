package king.kongguilds.Manager;

import io.lumine.mythic.lib.api.player.MMOPlayerData;
import io.lumine.mythic.lib.api.stat.modifier.StatModifier;
import io.lumine.mythic.lib.player.modifier.ModifierSource;
import io.lumine.mythic.lib.player.modifier.ModifierType;
import king.kongguilds.Main;
import king.kongguilds.Model.Guild;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import io.lumine.mythic.lib.api.player.EquipmentSlot;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Guild skill definitions, upgrades and MythicLib stat application.
 *
 * Skill data is loaded from skilltree.yml.
 */
public final class GuildSkillManager {

    public static final String MODIFIER_PREFIX = "kongguilds_skill_";

    private static final Map<String, Skill> SKILLS =
            new LinkedHashMap<>();

    private static File skillTreeFile;
    private static FileConfiguration skillTreeConfig;

    private GuildSkillManager() {
    }

    /**
     * Load skilltree.yml
     */
    public static void load(JavaPlugin plugin) {

        skillTreeFile = new File(
                plugin.getDataFolder(),
                "skilltree.yml"
        );

        if (!skillTreeFile.exists()) {
            try {
                if (!plugin.getDataFolder().exists()) {
                    plugin.getDataFolder().mkdirs();
                }

                if (plugin.getResource("skilltree.yml") != null) {
                    plugin.saveResource("skilltree.yml", false);
                    plugin.getLogger().info(
                            "Đã tạo skilltree.yml mặc định."
                    );
                } else {
                    plugin.getLogger().severe(
                            "Không tìm thấy skilltree.yml trong JAR!"
                    );
                    return;
                }

            } catch (Exception e) {
                plugin.getLogger().severe(
                        "Không thể tạo skilltree.yml!"
                );
                e.printStackTrace();
                return;
            }
        }

        skillTreeConfig =
                YamlConfiguration.loadConfiguration(
                        skillTreeFile
                );

        SKILLS.clear();

        ConfigurationSection section =
                skillTreeConfig.getConfigurationSection("skills");

        if (section == null) {
            plugin.getLogger().warning(
                    "skilltree.yml không có section 'skills'."
            );
            return;
        }

        for (String id : section.getKeys(false)) {

            String path = "skills." + id;

            String name =
                    color(
                            skillTreeConfig.getString(
                                    path + ".name",
                                    id
                            )
                    );

            String branch =
                    skillTreeConfig.getString(
                            path + ".branch",
                            "UNKNOWN"
                    );

            String stat =
                    skillTreeConfig.getString(
                            path + ".effect.stat",
                            ""
                    );

            String type =
                    skillTreeConfig.getString(
                            path + ".effect.type",
                            "FLAT"
                    );

            double value =
                    skillTreeConfig.getDouble(
                            path + ".effect.value",
                            0.0
                    );

            boolean percent =
                    type.equalsIgnoreCase("PERCENT");

            int maxLevel =
                    skillTreeConfig.getInt(
                            path + ".max-level",
                            1
                    );

            int requiredGuildLevel =
                    skillTreeConfig.getInt(
                            path + ".required-guild-level",
                            1
                    );

            String prerequisite =
                    skillTreeConfig.getString(
                            path + ".prerequisite",
                            null
                    );

            long costBase =
                    skillTreeConfig.getLong(
                            path + ".cost.base",
                            0L
                    );

            long costIncrease =
                    skillTreeConfig.getLong(
                            path + ".cost.increase",
                            0L
                    );

            int positionX = skillTreeConfig.getInt(
                    path + ".position.x",
                    0
            );

            int positionY = skillTreeConfig.getInt(
                    path + ".position.y",
                    0
            );

            Skill skill = new Skill(
                    id,
                    name,
                    branch,
                    stat,
                    value,
                    percent,
                    maxLevel,
                    requiredGuildLevel,
                    prerequisite,
                    costBase,
                    costIncrease,
                    positionX,
                    positionY
            );

            SKILLS.put(id, skill);
        }

        plugin.getLogger().info(
                "Loaded "
                        + SKILLS.size()
                        + " Guild Skills from skilltree.yml."
        );
    }

    /**
     * Reload skilltree.yml without restarting server.
     */
    public static void reload(JavaPlugin plugin) {
        load(plugin);
    }

    private static String color(String text) {

        if (text == null) {
            return "";
        }

        return ChatColor.translateAlternateColorCodes(
                '&',
                text
        );
    }

    public static Collection<Skill> getSkills() {

        return Collections.unmodifiableCollection(
                SKILLS.values()
        );
    }

    public static Skill get(String id) {

        return SKILLS.get(id);
    }

    public static List<Skill> getBranch(String branch) {

        List<Skill> result =
                new ArrayList<>();

        for (Skill skill : SKILLS.values()) {

            if (skill.branch.equalsIgnoreCase(branch)) {
                result.add(skill);
            }
        }

        return result;
    }

    public static int getLevel(
            Guild guild,
            String skillId
    ) {

        if (guild == null || skillId == null) {
            return 0;
        }

        return guild.getSkillLevel(skillId);
    }

    /**
     * Cost for the NEXT level.
     *
     * Formula:
     *
     * base + (currentLevel * increase)
     *
     * Example:
     *
     * base = 500
     * increase = 500
     *
     * level 0 -> 1 = 500
     * level 1 -> 2 = 1000
     * level 2 -> 3 = 1500
     */
    public static long getUpgradeCost(
            Guild guild,
            String skillId
    ) {

        Skill skill = get(skillId);

        if (skill == null) {
            return Long.MAX_VALUE;
        }

        int level =
                getLevel(
                        guild,
                        skillId
                );

        return skill.costBase
                + ((long) level * skill.costIncrease);
    }

    public static boolean canUpgrade(
            Guild guild,
            String skillId
    ) {

        Skill skill = get(skillId);

        if (guild == null || skill == null) {
            return false;
        }

        int current =
                getLevel(
                        guild,
                        skillId
                );

        // Max level
        if (current >= skill.maxLevel) {
            return false;
        }

        // Guild level requirement
        if (guild.getLevel()
                < skill.requiredGuildLevel) {

            return false;
        }

        // Prerequisite
        if (skill.prerequisite != null
                && getLevel(
                guild,
                skill.prerequisite
        ) < 1) {

            return false;
        }

        // Contribution
        return guild.getAvailableContribution()
                >= getUpgradeCost(
                guild,
                skillId
        );
    }

    public static boolean upgrade(
            Guild guild,
            String skillId
    ) {

        if (!canUpgrade(
                guild,
                skillId
        )) {
            return false;
        }

        long cost =
                getUpgradeCost(
                        guild,
                        skillId
                );

        if (!guild.spendContribution(cost)) {
            return false;
        }

        guild.setSkillLevel(
                skillId,
                getLevel(
                        guild,
                        skillId
                ) + 1
        );

        applyToGuild(guild);

        return true;
    }

    public static void applyToGuild(
            Guild guild
    ) {

        if (guild == null) {
            return;
        }

        for (UUID uuid :
                guild.getMembers().keySet()) {

            Player player =
                    Bukkit.getPlayer(uuid);

            if (player != null
                    && player.isOnline()) {

                apply(
                        player,
                        guild
                );
            }
        }
    }

    private static UUID getModifierUUID(
            String skillId
    ) {

        return UUID.nameUUIDFromBytes(
                (
                        MODIFIER_PREFIX
                                + skillId
                ).getBytes(
                        StandardCharsets.UTF_8
                )
        );
    }

    public static void remove(Player player) {
        if (player == null) return;

        MMOPlayerData data = MMOPlayerData.get(player);
        if (data == null) return;

        for (Skill skill : SKILLS.values()) {
            data.getStatMap()
                    .getInstance(skill.stat)
                    .removeModifier(getModifierUUID(skill.id));
        }
    }

    public static void apply(
            Player player,
            Guild guild
    ) {

        if (player == null || guild == null) {
            return;
        }

        MMOPlayerData data =
                MMOPlayerData.get(player);

        if (data == null) {
            Main.getInstance().getLogger().warning(
                    "[GuildSkill] MMOPlayerData NULL: "
                            + player.getName()
            );
            return;
        }

        /*
         * Xóa modifier cũ của KongGuilds
         */
        for (Skill skill : SKILLS.values()) {

            data.getStatMap()
                    .getInstance(skill.stat)
                    .removeModifier(
                            getModifierUUID(skill.id)
                    );
        }

        /*
         * Apply skill hiện tại
         */
        for (Skill skill : SKILLS.values()) {

            int level =
                    guild.getSkillLevel(skill.id);

            if (level <= 0) {
                continue;
            }

            double value =
                    skill.valuePerLevel * level;

            /*
             * PERCENT -> RELATIVE
             * FLAT   -> FLAT
             */
            ModifierType type =
                    skill.percent
                            ? ModifierType.RELATIVE
                            : ModifierType.FLAT;

            try {

                Main.getInstance().getLogger().info(
                        "[GuildSkill] APPLY"
                                + " player=" + player.getName()
                                + " skill=" + skill.id
                                + " stat=" + skill.stat
                                + " level=" + level
                                + " value=" + value
                                + " type=" + type
                );

                StatModifier modifier =
                        new StatModifier(
                                getModifierUUID(skill.id),
                                MODIFIER_PREFIX + skill.id,
                                skill.stat,
                                value,
                                type,
                                EquipmentSlot.OTHER,
                                ModifierSource.OTHER
                        );

                /*
                 * Register modifier vào MMOPlayerData
                 */
                modifier.register(data);

                Main.getInstance().getLogger().info(
                        "[GuildSkill] REGISTERED: "
                                + skill.stat
                                + " / "
                                + value
                                + " / "
                                + type
                );

            } catch (Exception e) {

                Main.getInstance().getLogger().severe(
                        "[GuildSkill] ERROR applying "
                                + skill.id
                                + " -> "
                                + skill.stat
                );

                e.printStackTrace();
            }
        }
    }

    public static FileConfiguration getSkillTreeConfig() {
        return skillTreeConfig;
    }

    public static final class Skill {

        private final String id;
        private final String name;
        private final String branch;
        private final String stat;

        private final double valuePerLevel;
        private final boolean percent;

        private final int maxLevel;
        private final int requiredGuildLevel;

        private final String prerequisite;

        private final long costBase;
        private final long costIncrease;

        private final int positionX;
        private final int positionY;

        private Skill(
                String id,
                String name,
                String branch,
                String stat,
                double valuePerLevel,
                boolean percent,
                int maxLevel,
                int requiredGuildLevel,
                String prerequisite,
                long costBase,
                long costIncrease,
                int positionX,
                int positionY
        ) {

            this.id = id;
            this.name = name;
            this.branch = branch;
            this.stat = stat;

            this.valuePerLevel =
                    valuePerLevel;

            this.percent = percent;

            this.maxLevel =
                    maxLevel;

            this.requiredGuildLevel =
                    requiredGuildLevel;

            this.prerequisite =
                    prerequisite;

            this.costBase =
                    costBase;

            this.costIncrease =
                    costIncrease;

            this.positionX = positionX;
            this.positionY = positionY;
        }

        public String getId() {
            return id;
        }

        public String getName() {
            return name;
        }

        public String getBranch() {
            return branch;
        }

        public String getStat() {
            return stat;
        }

        public double getPerLevel() {
            return valuePerLevel;
        }

        public boolean isPercent() {
            return percent;
        }

        public int getMaxLevel() {
            return maxLevel;
        }

        /**
         * Kept for compatibility with
         * existing GuiSkillTree.
         */
        public int getRow() {
            return requiredGuildLevel;
        }

        public int getRequiredGuildLevel() {
            return requiredGuildLevel;
        }

        public String getPrerequisite() {
            return prerequisite;
        }

        public long getCostBase() {
            return costBase;
        }

        public long getCostIncrease() {
            return costIncrease;
        }

        public int getPositionX() {
            return positionX;
        }

        public int getPositionY() {
            return positionY;
        }
    }
}