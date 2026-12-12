# Recovery baseline (Phase 00)

Status: original JAR inspected, source recovery pending. Do not deploy this branch as a restored build.

The user's original `KongGuildsSky-1.0-SNAPSHOT(1).jar` dated 2026-10-12 contains 61 class files, 38 top-level classes, class-file major 69 (Java 25), original Maven POM and YAML resources. SHA-256: `64a89c303e749f365f506d4488c5772bc076aa3f2ee1d52e17361a94d478d795`.

Required original features: GuiSkillTree (camera, lanes, coordinates), GuildSkillManager, AuctionManager, AuctionDetailGUI, AuctionHistoryGUI, BossLootManager, BossLootGUI, MythicMobDropListener, GuildCreateGUI, GuildCreateListener, GuildIconConfig, original contribution fields and all original GUI layouts. Preserve exact skilltree.yml. No Guild Base in the final merged build, but first recover the full original source without deletions. Preserve original plugin data directory and JSON fields. Phase 01/02 must be merged only after original recovery and compilation checks. Do not substitute the January source for the October JAR.

The recovery package supplied in chat contains the original JAR, original resources, javap bytecode and local Vineflower launcher. Decompilation could not run in the current environment because the decompiler download failed. Main remains unchanged. This branch contains Phase 02 source plus this note, NOT the recovered implementation.
