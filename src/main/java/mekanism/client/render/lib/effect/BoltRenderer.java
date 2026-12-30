package mekanism.client.render.lib.effect;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import mekanism.client.render.MekanismRenderType;
import mekanism.common.lib.effect.BoltEffect;
import mekanism.common.lib.effect.BoltEffect.BoltQuads;
import mekanism.common.lib.effect.BoltEffect.FadeFunction.RenderBounds;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;

public class BoltRenderer {

    /// Amount of times per tick we refresh. 3 implies 60 Hz.
    private static final float REFRESH_TIME = 3F;
    /// We will keep track of an owner's render data for 5 seconds after there are no bolts remaining.
    private static final double MAX_OWNER_TRACK_TIME = 5 * SharedConstants.TICKS_PER_SECOND;

    private Timestamp refreshTimestamp = new Timestamp();

    private final RandomSource random = RandomSource.create();
    private final Minecraft minecraft = Minecraft.getInstance();

    private final Map<Object, BoltOwnerData> boltOwners = new Object2ObjectOpenHashMap<>();

    public boolean hasBoltsToRender() {
        synchronized (boltOwners) {
            return boltOwners.values().stream().anyMatch(data -> !data.bolts.isEmpty());
        }
    }

    public List<BoltQuadSnapshot> extractSnapshot(long gameTime, float partialTicks, @Nullable Vec3 cameraPos, boolean advanceTime) {
        Timestamp timestamp = new Timestamp(gameTime, partialTicks);
        boolean refresh = advanceTime && timestamp.isPassed(refreshTimestamp, 1 / REFRESH_TIME);
        if (refresh) {
            refreshTimestamp = timestamp;
        }
        List<BoltQuadSnapshot> snapshots = new ArrayList<>();
        synchronized (boltOwners) {
            for (Iterator<Map.Entry<Object, BoltOwnerData>> iter = boltOwners.entrySet().iterator(); iter.hasNext(); ) {
                Map.Entry<Object, BoltOwnerData> entry = iter.next();
                BoltOwnerData data = entry.getValue();
                // tick our bolts based on the refresh rate, removing if they're now finished
                if (refresh) {
                    tickAndRemove(data, timestamp);
                }
                if (advanceTime && data.bolts.isEmpty() && data.lastBolt != null && data.lastBolt.getSpawnFunction().isConsecutive()) {
                    data.addBolt(new BoltInstance(data.lastBolt, timestamp), timestamp, random);
                }
                for (BoltInstance bolt : data.bolts) {
                    bolt.collect(snapshots, timestamp, cameraPos);
                }

                if (advanceTime && data.bolts.isEmpty() && timestamp.isPassed(data.lastUpdateTimestamp, MAX_OWNER_TRACK_TIME)) {
                    iter.remove();
                }
            }
        }
        return snapshots.isEmpty() ? Collections.emptyList() : List.copyOf(snapshots);
    }

    public static void submit(List<BoltQuadSnapshot> quads, PoseStack poseStack, SubmitNodeCollector nodeCollector) {
        if (quads.isEmpty()) {
            return;
        }
        nodeCollector.submitCustomGeometry(poseStack, MekanismRenderType.MEK_LIGHTNING, (pose, buffer) -> {
            Matrix4f matrix = pose.pose();
            for (BoltQuadSnapshot quad : quads) {
                int argb = quad.argb();
                for (Vec3 v : quad.vertices()) {
                    buffer.addVertex(matrix, (float) v.x, (float) v.y, (float) v.z)
                          .setColor(argb);
                }
            }
        });
    }

    public void render(long gameTime, float partialTicks, PoseStack matrixStack, SubmitNodeCollector nodeCollector) {
        render(gameTime, partialTicks, matrixStack, nodeCollector, null);
    }

    public void render(long gameTime, float partialTicks, PoseStack matrixStack, SubmitNodeCollector nodeCollector, @Nullable Vec3 cameraPos) {
        Timestamp timestamp = new Timestamp(gameTime, partialTicks);
        if (tickOwners(timestamp)) {
            nodeCollector.submitCustomGeometry(matrixStack, MekanismRenderType.MEK_LIGHTNING, (pose, buffer) -> renderBolts(pose.pose(), buffer, timestamp, cameraPos));
        }
    }

    public void render(long gameTime, float partialTicks, PoseStack matrixStack, MultiBufferSource bufferIn) {
        render(gameTime, partialTicks, matrixStack, bufferIn, null);
    }

    public void render(long gameTime, float partialTicks, PoseStack matrixStack, MultiBufferSource bufferIn, @Nullable Vec3 cameraPos) {
        Timestamp timestamp = new Timestamp(gameTime, partialTicks);
        if (tickOwners(timestamp)) {
            VertexConsumer buffer = bufferIn.getBuffer(MekanismRenderType.MEK_LIGHTNING);
            renderBolts(matrixStack.last().pose(), buffer, timestamp, cameraPos);
        }
    }

    private boolean tickOwners(Timestamp timestamp) {
        boolean refresh = timestamp.isPassed(refreshTimestamp, 1 / REFRESH_TIME);
        if (refresh) {
            refreshTimestamp = timestamp;
        }
        boolean hasBolts = false;
        synchronized (boltOwners) {
            for (Iterator<Map.Entry<Object, BoltOwnerData>> iter = boltOwners.entrySet().iterator(); iter.hasNext(); ) {
                Map.Entry<Object, BoltOwnerData> entry = iter.next();
                BoltOwnerData data = entry.getValue();
                // tick our bolts based on the refresh rate, removing if they're now finished
                if (refresh) {
                    tickAndRemove(data, timestamp);
                }
                if (data.bolts.isEmpty() && data.lastBolt != null && data.lastBolt.getSpawnFunction().isConsecutive()) {
                    data.addBolt(new BoltInstance(data.lastBolt, timestamp), timestamp, random);
                }
                if (!data.bolts.isEmpty()) {
                    hasBolts = true;
                } else if (timestamp.isPassed(data.lastUpdateTimestamp, MAX_OWNER_TRACK_TIME)) {
                    iter.remove();
                }
            }
        }
        return hasBolts;
    }

    private void renderBolts(Matrix4f matrix, VertexConsumer buffer, Timestamp timestamp, @Nullable Vec3 cameraPos) {
        synchronized (boltOwners) {
            for (BoltOwnerData data : boltOwners.values()) {
                for (BoltInstance bolt : data.bolts) {
                    bolt.render(matrix, buffer, timestamp, cameraPos);
                }
            }
        }
    }

    public List<BoltGuiQuads> collectGuiQuads(long gameTime, float partialTicks) {
        Timestamp timestamp = new Timestamp(gameTime, partialTicks);
        boolean refresh = timestamp.isPassed(refreshTimestamp, 1 / REFRESH_TIME);
        if (refresh) {
            refreshTimestamp = timestamp;
        }
        List<BoltGuiQuads> result = new ArrayList<>();
        synchronized (boltOwners) {
            for (Iterator<Map.Entry<Object, BoltOwnerData>> iter = boltOwners.entrySet().iterator(); iter.hasNext(); ) {
                Map.Entry<Object, BoltOwnerData> entry = iter.next();
                BoltOwnerData data = entry.getValue();
                if (refresh) {
                    tickAndRemove(data, timestamp);
                }
                if (data.bolts.isEmpty() && data.lastBolt != null && data.lastBolt.getSpawnFunction().isConsecutive()) {
                    data.addBolt(new BoltInstance(data.lastBolt, timestamp), timestamp, random);
                }
                for (BoltInstance bolt : data.bolts) {
                    BoltGuiQuads guiQuads = bolt.collectGuiQuads(timestamp);
                    if (guiQuads != null) {
                        result.add(guiQuads);
                    }
                }
                if (data.bolts.isEmpty() && timestamp.isPassed(data.lastUpdateTimestamp, MAX_OWNER_TRACK_TIME)) {
                    iter.remove();
                }
            }
        }
        return result;
    }

    public record BoltQuadSnapshot(List<Vec3> vertices, int argb) {
    }

    private static void tickAndRemove(BoltOwnerData data, Timestamp timestamp) {
        Iterator<BoltInstance> iterator = data.bolts.iterator();
        //noinspection Java8CollectionRemoveIf: requires capture
        while (iterator.hasNext()) {
            if (iterator.next().tick(timestamp)) {
                iterator.remove();
            }
        }
    }

    @Deprecated//TODO - 26.1: Try to replace all usages of this with one that gets the game time from a render state
    public void update(Object owner, BoltEffect newBoltData, float partialTicks) {
        if (minecraft.level == null) {
            return;
        }
        update(owner, newBoltData, minecraft.level.getGameTime(), partialTicks);
    }

    public void update(Object owner, BoltEffect newBoltData, long gameTime, float partialTicks) {
        synchronized (boltOwners) {
            BoltOwnerData data = boltOwners.computeIfAbsent(owner, o -> new BoltOwnerData());
            data.lastBolt = newBoltData;
            Timestamp timestamp = new Timestamp(gameTime, partialTicks);
            if ((!data.lastBolt.getSpawnFunction().isConsecutive() || data.bolts.isEmpty()) && timestamp.isPassed(data.lastBoltTimestamp, data.lastBoltDelay)) {
                data.addBolt(new BoltInstance(newBoltData, timestamp), timestamp, random);
            }
            data.lastUpdateTimestamp = timestamp;
        }
    }

    public static class BoltOwnerData {

        private final Set<BoltInstance> bolts = new ObjectOpenHashSet<>();
        @Nullable
        private BoltEffect lastBolt;
        private Timestamp lastBoltTimestamp = new Timestamp();
        private Timestamp lastUpdateTimestamp = new Timestamp();
        private double lastBoltDelay;

        private void addBolt(BoltInstance instance, Timestamp timestamp, RandomSource random) {
            bolts.add(instance);
            lastBoltDelay = instance.bolt.getSpawnFunction().getSpawnDelay(random);
            lastBoltTimestamp = timestamp;
        }
    }

    public static class BoltInstance {

        private final BoltEffect bolt;
        private final List<BoltQuads> renderQuads;
        private final Timestamp createdTimestamp;

        public BoltInstance(BoltEffect bolt, Timestamp timestamp) {
            this.bolt = bolt;
            this.renderQuads = bolt.generate();
            this.createdTimestamp = timestamp;
        }

        public void collect(List<BoltQuadSnapshot> out, Timestamp timestamp, @Nullable Vec3 cameraPos) {
            float lifeScale = timestamp.subtract(createdTimestamp).value() / bolt.getLifespan();
            RenderBounds bounds = bolt.getFadeFunction().getRenderBounds(renderQuads.size(), lifeScale);
            int argb = bolt.getColor().argb();
            for (int i = bounds.start(); i < bounds.end(); i++) {
                List<Vec3> vecs = renderQuads.get(i).getVecs();
                List<Vec3> shifted = new ArrayList<>(vecs.size());
                for (Vec3 v : vecs) {
                    shifted.add(cameraPos == null ? v : v.subtract(cameraPos));
                }
                out.add(new BoltQuadSnapshot(shifted, argb));
            }
        }

        public void render(Matrix4f matrix, VertexConsumer buffer, Timestamp timestamp, @Nullable Vec3 cameraPos) {
            float lifeScale = timestamp.subtract(createdTimestamp).value() / bolt.getLifespan();
            RenderBounds bounds = bolt.getFadeFunction().getRenderBounds(renderQuads.size(), lifeScale);
            for (int i = bounds.start(); i < bounds.end(); i++) {
                for (Vec3 v : renderQuads.get(i).getVecs()) {
                    Vec3 shiftedVertex = cameraPos == null ? v : v.subtract(cameraPos);
                    buffer.addVertex(matrix, (float) shiftedVertex.x, (float) shiftedVertex.y, (float) shiftedVertex.z)
                          .setColor(bolt.getColor().argb());
                }
            }
        }

        @Nullable
        public BoltGuiQuads collectGuiQuads(Timestamp timestamp) {
            float lifeScale = timestamp.subtract(createdTimestamp).value() / bolt.getLifespan();
            RenderBounds bounds = bolt.getFadeFunction().getRenderBounds(renderQuads.size(), lifeScale);
            if (bounds.start() >= bounds.end()) {
                return null;
            }
            return new BoltGuiQuads(renderQuads, bounds.start(), bounds.end(), bolt.getColor().argb());
        }

        public boolean tick(Timestamp timestamp) {
            return timestamp.isPassed(createdTimestamp, bolt.getLifespan());
        }
    }

    public record BoltGuiQuads(List<BoltQuads> quads, int start, int end, int color) {
    }

    public static class Timestamp {

        private final long ticks;
        private final float partial;

        public Timestamp() {
            this(0, 0);
        }

        public Timestamp(long ticks, float partial) {
            this.ticks = ticks;
            this.partial = partial;
        }

        public Timestamp subtract(Timestamp other) {
            long newTicks = ticks - other.ticks;
            float newPartial = partial - other.partial;
            if (newPartial < 0) {
                newPartial += 1;
                newTicks -= 1;
            }
            return new Timestamp(newTicks, newPartial);
        }

        public float value() {
            return ticks + partial;
        }

        public boolean isPassed(Timestamp prev, double duration) {
            long ticksPassed = ticks - prev.ticks;
            if (ticksPassed > duration) {
                return true;
            }
            duration -= ticksPassed;
            if (duration >= 1) {
                return false;
            }
            return (partial - prev.partial) >= duration;
        }
    }
}
