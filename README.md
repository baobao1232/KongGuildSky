# KongGuildSky — Phase 00 recovery

This is the restored source from the owner's KongGuildsSky.zip, not the older January baseline. The original plugin name, data format, Java 25 and Paper 1.21.8 are retained.

Preserved: original nine GUI classes (including camera-based Guild Skill Tree), skilltree.yml, GuildSkillManager, Auction and history, Boss Loot and MythicMobs, Guild creation, nametags, contribution and member limits. No GUI redesign.

Removed only the dedicated Guild Base, FAWE, WorldGuard and hologram hooks/dependencies, with limited membership and persistence fixes. Legacy baseID remains for JSON compatibility. No world cleanup is performed. Phase 02 is not merged into this restored baseline.

Build with JDK 25 and Maven: `mvn clean package` or BUILD.bat. Back up plugins/KongGuildsSky before testing. Maven build and runtime testing have not yet been verified. Original resource configuration is retained. Local library binaries not referenced by the Maven POM are not included.
