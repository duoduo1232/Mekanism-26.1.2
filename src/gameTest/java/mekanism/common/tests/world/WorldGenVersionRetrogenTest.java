package mekanism.common.tests.world;

import java.util.ArrayList;
import java.util.List;
import mekanism.common.CommonWorldTickHandler;
import mekanism.common.config.MekanismConfig;
import mekanism.common.registries.MekanismAttachmentTypes;
import mekanism.common.tests.helpers.MekGameTestHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.EmptyTemplate;
import net.neoforged.testframework.gametest.GameTest;
import org.jspecify.annotations.Nullable;

@ForEachTest(groups = "world.retrogen")
public class WorldGenVersionRetrogenTest {

    private static class TrackingWorldTickHandler extends CommonWorldTickHandler {

        final List<ChunkPos> queuedChunks = new ArrayList<>();

        @Override
        public void addRegenChunk(ResourceKey<Level> dimension, ChunkPos chunkCoord) {
            queuedChunks.add(chunkCoord);
            super.addRegenChunk(dimension, chunkCoord);
        }
    }

    @GameTest
    @EmptyTemplate
    @TestHolder(description = "Tests that newly generated chunks record userGenVersion without being queued for retrogen.")
    public static void testNewChunkRecordsVersionWithoutQueuing(final MekGameTestHelper helper) {
        helper.succeedIf(() -> {
            ServerLevel level = helper.getLevel();
            LevelChunk chunk = level.getChunkAt(helper.absolutePos(BlockPos.ZERO));
            boolean oldEnableRegen = MekanismConfig.world.enableRegeneration.get();
            int oldUserGenVersion = MekanismConfig.world.userGenVersion.get();
            Integer oldAttachment = chunk.getExistingDataOrNull(MekanismAttachmentTypes.WORLD_GEN_VERSION);
            try {
                MekanismConfig.world.enableRegeneration.set(true);
                MekanismConfig.world.userGenVersion.set(2);
                chunk.removeData(MekanismAttachmentTypes.WORLD_GEN_VERSION);

                TrackingWorldTickHandler handler = new TrackingWorldTickHandler();
                handler.onChunkLoad(new ChunkEvent.Load(chunk, true));

                helper.assertTrue(handler.queuedChunks.isEmpty(), "New chunk should not be queued for retrogen");
                Integer storedVersion = chunk.getExistingDataOrNull(MekanismAttachmentTypes.WORLD_GEN_VERSION);
                helper.assertTrue(Integer.valueOf(2).equals(storedVersion),
                      "Expected new chunk WORLD_GEN_VERSION to be 2, got " + storedVersion);
            } finally {
                restoreState(chunk, oldEnableRegen, oldUserGenVersion, oldAttachment);
            }
        });
    }

    @GameTest
    @EmptyTemplate
    @TestHolder(description = "Tests that existing chunks with older versions queue for retrogen, update version on tick, and do not re-queue afterwards.")
    public static void testExistingChunkQueuesAndUpdatesVersionOnRetrogen(final MekGameTestHelper helper) {
        helper.succeedIf(() -> {
            ServerLevel level = helper.getLevel();
            LevelChunk chunk = level.getChunkAt(helper.absolutePos(BlockPos.ZERO));
            boolean oldEnableRegen = MekanismConfig.world.enableRegeneration.get();
            int oldUserGenVersion = MekanismConfig.world.userGenVersion.get();
            Integer oldAttachment = chunk.getExistingDataOrNull(MekanismAttachmentTypes.WORLD_GEN_VERSION);
            try {
                MekanismConfig.world.enableRegeneration.set(true);
                MekanismConfig.world.userGenVersion.set(2);
                chunk.removeData(MekanismAttachmentTypes.WORLD_GEN_VERSION);

                TrackingWorldTickHandler handler = new TrackingWorldTickHandler();
                handler.onChunkLoad(new ChunkEvent.Load(chunk, false));

                helper.assertTrue(handler.queuedChunks.size() == 1 && handler.queuedChunks.getFirst().equals(chunk.getPos()),
                      "Expected existing chunk to be queued for retrogen once");
                helper.assertTrue(chunk.getExistingDataOrNull(MekanismAttachmentTypes.WORLD_GEN_VERSION) == null,
                      "Chunk WORLD_GEN_VERSION should not be updated before retrogen runs");

                handler.onTick(new LevelTickEvent.Post(() -> true, level));

                Integer updatedVersion = chunk.getExistingDataOrNull(MekanismAttachmentTypes.WORLD_GEN_VERSION);
                helper.assertTrue(Integer.valueOf(2).equals(updatedVersion),
                      "Expected chunk WORLD_GEN_VERSION to be updated to 2 after retrogen, got " + updatedVersion);

                handler.queuedChunks.clear();
                handler.onChunkLoad(new ChunkEvent.Load(chunk, false));
                helper.assertTrue(handler.queuedChunks.isEmpty(),
                      "Chunk should not be queued again once WORLD_GEN_VERSION matches userGenVersion");
            } finally {
                restoreState(chunk, oldEnableRegen, oldUserGenVersion, oldAttachment);
            }
        });
    }

    @GameTest
    @EmptyTemplate
    @TestHolder(description = "Tests that loading existing chunks with retrogen disabled neither queues nor writes WORLD_GEN_VERSION.")
    public static void testDisabledRetrogenDoesNotQueueOrWriteAttachment(final MekGameTestHelper helper) {
        helper.succeedIf(() -> {
            ServerLevel level = helper.getLevel();
            LevelChunk chunk = level.getChunkAt(helper.absolutePos(BlockPos.ZERO));
            boolean oldEnableRegen = MekanismConfig.world.enableRegeneration.get();
            int oldUserGenVersion = MekanismConfig.world.userGenVersion.get();
            Integer oldAttachment = chunk.getExistingDataOrNull(MekanismAttachmentTypes.WORLD_GEN_VERSION);
            try {
                MekanismConfig.world.enableRegeneration.set(false);
                MekanismConfig.world.userGenVersion.set(2);
                chunk.removeData(MekanismAttachmentTypes.WORLD_GEN_VERSION);

                TrackingWorldTickHandler handler = new TrackingWorldTickHandler();
                handler.onChunkLoad(new ChunkEvent.Load(chunk, false));

                helper.assertTrue(handler.queuedChunks.isEmpty(), "Existing chunk should not queue when retrogen is disabled");
                helper.assertTrue(chunk.getExistingDataOrNull(MekanismAttachmentTypes.WORLD_GEN_VERSION) == null,
                      "WORLD_GEN_VERSION attachment should not be written when retrogen is disabled");
            } finally {
                restoreState(chunk, oldEnableRegen, oldUserGenVersion, oldAttachment);
            }
        });
    }

    @GameTest
    @EmptyTemplate
    @TestHolder(description = "Tests that chunks whose retrogen is skipped or interrupted retain their old version and re-queue on next load.")
    public static void testDeferredRetrogenPreservesOldVersionAndRequeues(final MekGameTestHelper helper) {
        helper.succeedIf(() -> {
            ServerLevel level = helper.getLevel();
            LevelChunk chunk = level.getChunkAt(helper.absolutePos(BlockPos.ZERO));
            boolean oldEnableRegen = MekanismConfig.world.enableRegeneration.get();
            int oldUserGenVersion = MekanismConfig.world.userGenVersion.get();
            Integer oldAttachment = chunk.getExistingDataOrNull(MekanismAttachmentTypes.WORLD_GEN_VERSION);
            try {
                MekanismConfig.world.enableRegeneration.set(true);
                MekanismConfig.world.userGenVersion.set(2);
                chunk.setData(MekanismAttachmentTypes.WORLD_GEN_VERSION, 1);

                TrackingWorldTickHandler handler = new TrackingWorldTickHandler();
                handler.onChunkLoad(new ChunkEvent.Load(chunk, false));
                helper.assertTrue(handler.queuedChunks.size() == 1, "Expected chunk with version 1 to be queued");

                //Disabling retrogen before tick runs must not advance the chunk's stored version
                MekanismConfig.world.enableRegeneration.set(false);
                handler.onTick(new LevelTickEvent.Post(() -> true, level));
                helper.assertTrue(Integer.valueOf(1).equals(chunk.getExistingDataOrNull(MekanismAttachmentTypes.WORLD_GEN_VERSION)),
                      "WORLD_GEN_VERSION should remain 1 when retrogen is disabled before tick");

                //Simulate chunk unloading / queue clearing before retrogen runs, then reloading with retrogen enabled
                MekanismConfig.world.enableRegeneration.set(true);
                handler.resetChunkData();
                handler.queuedChunks.clear();
                handler.onChunkLoad(new ChunkEvent.Load(chunk, false));
                helper.assertTrue(handler.queuedChunks.size() == 1 && handler.queuedChunks.getFirst().equals(chunk.getPos()),
                      "Expected chunk with preserved version 1 to re-queue on next load");

                //Ensure unloaded chunk positions in the queue are safely skipped without error
                handler.addRegenChunk(level.dimension(), new ChunkPos(100_000, 100_000));
                handler.onTick(new LevelTickEvent.Post(() -> true, level));

                helper.assertTrue(Integer.valueOf(2).equals(chunk.getExistingDataOrNull(MekanismAttachmentTypes.WORLD_GEN_VERSION)),
                      "Expected chunk WORLD_GEN_VERSION to advance to 2 after retrogen tick");
            } finally {
                restoreState(chunk, oldEnableRegen, oldUserGenVersion, oldAttachment);
            }
        });
    }

    private static void restoreState(LevelChunk chunk, boolean oldEnableRegen, int oldUserGenVersion, @Nullable Integer oldAttachment) {
        MekanismConfig.world.enableRegeneration.set(oldEnableRegen);
        MekanismConfig.world.userGenVersion.set(oldUserGenVersion);
        if (oldAttachment == null) {
            chunk.removeData(MekanismAttachmentTypes.WORLD_GEN_VERSION);
        } else {
            chunk.setData(MekanismAttachmentTypes.WORLD_GEN_VERSION, oldAttachment);
        }
    }
}
