package mekanism.client.render.tileentity;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import mekanism.client.render.lib.effect.BillboardingEffectRenderer;
import mekanism.client.render.lib.effect.BillboardingEffectRenderer.BillboardRenderData;
import mekanism.client.render.lib.effect.BoltRenderer;
import mekanism.client.render.lib.effect.BoltRenderer.BoltQuadSnapshot;
import mekanism.client.render.tileentity.RenderSPS.SPSRenderState;
import mekanism.common.base.ProfilerConstants;
import mekanism.common.content.sps.SPSMultiblockData;
import mekanism.common.content.sps.SPSMultiblockData.CoilData;
import mekanism.common.lib.Color;
import mekanism.common.lib.effect.BoltEffect;
import mekanism.common.lib.effect.BoltEffect.BoltRenderInfo;
import mekanism.common.lib.effect.BoltEffect.SpawnFunction;
import mekanism.common.lib.math.Plane;
import mekanism.common.lib.math.voxel.VoxelCuboid.CuboidSide;
import mekanism.common.particle.SPSOrbitEffect;
import mekanism.common.tile.multiblock.TileEntitySPSCasing;
import mekanism.common.util.MekanismUtils;
import mekanism.common.util.MekanismUtils.ResourceType;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

public class RenderSPS extends MultiblockTileEntityRenderer<SPSMultiblockData, TileEntitySPSCasing, SPSRenderState> {

    private static final Identifier CORE_TEXTURE = MekanismUtils.getResource(ResourceType.RENDER, "energy_effect.png");
    private static final int CORE_GRID_SIZE = 4;
    private static final int CORE_COLOR = Color.rgbai(255, 255, 255, 240).argb();
    private static final Map<UUID, BoltRenderer> boltRendererMap = new HashMap<>();
    private static final float MIN_SCALE = 0.1F, MAX_SCALE = 4F;
    private static final RandomSource rand = RandomSource.create();

    public static void clearBoltRenderers() {
        boltRendererMap.clear();
    }

    public RenderSPS(BlockEntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public SPSRenderState createRenderState() {
        return new SPSRenderState();
    }

    @Override
    public void extractRenderState(TileEntitySPSCasing sps, SPSRenderState state, float partialTick, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        super.extractRenderState(sps, state, partialTick, cameraPosition, breakProgress);
        SPSMultiblockData multiblock = sps.getMultiblock();
        state.setProcessed(multiblock.lastProcessed);

        state.center = Vec3.atLowerCornerOf(multiblock.getMinPos())
              .add(Vec3.atLowerCornerOf(multiblock.getMaxPos()))
              .add(1, 1, 1)
              .scale(0.5);

        BlockPos pos = state.blockPos;
        long gameTime = sps.getLevel() != null ? sps.getLevel().getGameTime() : 0L;
        state.renderTick = (int) gameTime;
        BoltRenderer bolts = boltRendererMap.computeIfAbsent(multiblock.inventoryID, mb -> new BoltRenderer());

        boolean tickingNormally = isTickingNormally(sps);
        if (tickingNormally) {
            int targetEffectCount = 0;
            Vec3 renderCenter = state.center.subtract(pos.getX(), pos.getY(), pos.getZ());
            for (CoilData data : multiblock.coilData.coilMap.values()) {
                if (data.prevLevel > 0) {
                    bolts.update(data.coilPos.hashCode(), getBoltFromData(data, pos, renderCenter), gameTime, partialTick);
                }
            }
            if (multiblock.lastReceivedEnergy > 0) {
                if (rand.nextDouble() < state.lerpEnergy(0.01F, 0.4F)) {
                    CuboidSide side = Util.getRandom(CuboidSide.SIDES, rand);
                    Plane plane = Plane.getInnerCuboidPlane(multiblock.getBounds(), side);
                    Vec3 endPos = plane.getRandomPoint(rand).subtract(pos.getX(), pos.getY(), pos.getZ());
                    BoltEffect bolt = new BoltEffect(BoltRenderInfo.ELECTRICITY, renderCenter, endPos, 15)
                          .size(0.01F * state.lerpEnergy(0.5F, 5))
                          .lifespan(8)
                          .spawn(SpawnFunction.NO_DELAY);
                    bolts.update(31 * side.hashCode() + endPos.hashCode(), bolt, gameTime, partialTick);
                }
                targetEffectCount = (int) state.lerpEnergy(10, 120);
            }

            if (sps.orbitEffects.size() > targetEffectCount) {
                sps.orbitEffects.poll();
            } else if (sps.orbitEffects.size() < targetEffectCount && rand.nextDouble() < 0.5) {
                sps.orbitEffects.add(new SPSOrbitEffect(multiblock, state.center));
            }
        }

        state.boltQuads = bolts.extractSnapshot(gameTime, partialTick, null, tickingNormally);
        if (state.processed > 0 && state.center != null) {
            state.coreEffect = new BillboardRenderData(CORE_TEXTURE, CORE_GRID_SIZE, state.center, state.lerpEnergy(MIN_SCALE, MAX_SCALE), CORE_COLOR);
        } else {
            state.coreEffect = null;
        }
        if (sps.orbitEffects.isEmpty()) {
            state.orbitEffects = Collections.emptyList();
        } else {
            List<BillboardRenderData> orbitSnapshots = new ArrayList<>(sps.orbitEffects.size());
            for (SPSOrbitEffect effect : sps.orbitEffects) {
                orbitSnapshots.add(BillboardRenderData.from(effect, partialTick));
            }
            state.orbitEffects = orbitSnapshots;
        }
    }

    @Override
    public void submit(SPSRenderState state, PoseStack poseStack, SubmitNodeCollector nodeCollector, CameraRenderState camera) {
        BoltRenderer.submit(state.boltQuads, poseStack, nodeCollector);

        if (state.coreEffect == null && state.orbitEffects.isEmpty()) {
            return;
        }
        poseStack.pushPose();
        //Because our center points are the center of the multiblock, we translate back to 0,0,0
        poseStack.translate(-state.blockPos.getX(), -state.blockPos.getY(), -state.blockPos.getZ());

        if (state.coreEffect != null) {
            BillboardingEffectRenderer.submit(state.coreEffect, camera, nodeCollector, poseStack, state.renderTick);
        }

        for (BillboardRenderData effect : state.orbitEffects) {
            BillboardingEffectRenderer.submit(effect, camera, nodeCollector, poseStack, state.renderTick);
        }
        poseStack.popPose();
    }

    private static BoltEffect getBoltFromData(CoilData data, BlockPos pos, Vec3 center) {
        Vec3 start = data.coilPos.relative(data.side).getCenter();
        start = start.add(Vec3.atLowerCornerOf(data.side.getUnitVec3i()).scale(0.5));
        int count = 1 + (data.prevLevel - 1) / 2;
        float size = 0.01F * data.prevLevel;
        return new BoltEffect(BoltRenderInfo.ELECTRICITY, start.subtract(pos.getX(), pos.getY(), pos.getZ()), center, 15)
              .count(count).size(size).lifespan(8).spawn(SpawnFunction.delay(4));
    }

    @Override
    protected String getProfilerSection() {
        return ProfilerConstants.SPS;
    }

    @Override
    protected boolean shouldRender(TileEntitySPSCasing tile, SPSMultiblockData multiblock, Vec3 camera) {
        return super.shouldRender(tile, multiblock, camera) && multiblock.getBounds() != null;
    }

    public static class SPSRenderState extends BlockEntityRenderState {

        @Nullable
        public Vec3 center;
        public double processed;
        public float energyScale;
        public int renderTick;
        public List<BoltQuadSnapshot> boltQuads = Collections.emptyList();
        @Nullable
        public BillboardRenderData coreEffect;
        public List<BillboardRenderData> orbitEffects = Collections.emptyList();

        public void setProcessed(double processed) {
            this.processed = processed;
            this.energyScale = Math.clamp((float) (Math.log10(processed) + 2) / 4, 0, 1);
        }

        public float lerpEnergy(float min, float max) {
            return Mth.lerp(energyScale, min, max);
        }
    }
}
