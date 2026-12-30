package mekanism.client.render.transmitter;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import mekanism.client.model.MekanismModelCache;
import mekanism.client.render.tileentity.MekanismTileEntityRenderer;
import mekanism.common.config.MekanismConfig;
import mekanism.common.tile.transmitter.TileEntityTransmitter;
import mekanism.common.util.EnumUtils;
import mekanism.common.util.MekanismUtils;
import mekanism.common.util.MekanismUtils.ResourceType;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

public abstract class RenderTransmitterBase<TRANSMITTER extends TileEntityTransmitter, STATE extends TransmitterRenderState> extends MekanismTileEntityRenderer<TRANSMITTER, STATE> {

    public static final Identifier MODEL_LOCATION = MekanismUtils.getResource(ResourceType.MODEL, "transmitter_contents.obj");
    private static final Map<ContentsModelData, List<BakedQuad>> contentModelCache = new Object2ObjectOpenHashMap<>();
    private static final Vector3f NORMAL = new Vector3f(1, 1, 1).normalize();

    static {
        MekanismModelCache.INSTANCE.reloadCallback(RenderTransmitterBase::onStitch);
    }

    public static void onStitch() {
        contentModelCache.clear();
    }

    private static List<BakedQuad> getBakedQuads(List<String> visible, TextureAtlasSprite icon) {
        if (visible.isEmpty()) {
            return Collections.emptyList();
        }
        ContentsModelData modelData = new ContentsModelData(List.copyOf(visible), icon);
        List<BakedQuad> modelQuads = contentModelCache.get(modelData);
        if (modelQuads == null) {
            modelQuads = MekanismModelCache.INSTANCE.TRANSMITTER_CONTENTS.bakeQuads(modelData.visible, modelData.icon);
            if (!modelQuads.isEmpty()) {
                contentModelCache.put(modelData, modelQuads);
            }
        }
        return modelQuads;
    }

    protected RenderTransmitterBase(BlockEntityRendererProvider.Context context) {
        super(context);
    }

    protected void extractConnectionContents(TRANSMITTER transmitter, STATE state) {
        List<String> list = new ArrayList<>(EnumUtils.DIRECTIONS.length);
        for (Direction side : EnumUtils.DIRECTIONS) {
            list.add(side.getSerializedName() + transmitter.getTransmitter().getConnectionType(side).name());
        }
        state.connectionContents = list;
    }

    protected void renderModel(PoseStack matrix, SubmitNodeCollector nodeCollector, RenderType renderType, int rgb, float alpha, int light, int overlayLight,
          TextureAtlasSprite icon, @Nullable List<String> visible) {
        renderModel(matrix, nodeCollector, renderType, ARGB.color(ARGB.as8BitChannel(alpha), rgb), light, overlayLight, icon, visible);
    }

    protected void renderModel(PoseStack matrix, SubmitNodeCollector nodeCollector, RenderType renderType, int argb, int light, int overlayLight,
          TextureAtlasSprite icon, @Nullable List<String> visible) {
        if (visible == null || visible.isEmpty()) {
            return;
        }
        List<BakedQuad> quads = getBakedQuads(visible, icon);
        if (quads.isEmpty()) {
            return;
        }
        nodeCollector.submitCustomGeometry(matrix, renderType, (pose, builder) -> {
            Matrix4f poseMatrix = pose.pose();
            //Use a normal that ignores diffuse lighting in the same way we do in RenderResizableCuboid
            Vector3f normal = pose.transformNormal(NORMAL, new Vector3f());
            Vector3f pos = new Vector3f();
            for (BakedQuad quad : quads) {
                putQuad(builder, poseMatrix, pos, normal, quad, argb, light, overlayLight);
            }
        });
    }

    private static void putQuad(VertexConsumer builder, Matrix4f poseMatrix, Vector3f pos, Vector3f normal, BakedQuad quad, int argb, int light, int overlayLight) {
        for (int vertex = 0; vertex < 4; vertex++) {
            Vector3fc position = quad.position(vertex);
            long packedUv = quad.packedUV(vertex);
            int vertexColor = ARGB.multiply(argb, quad.bakedColors().color(vertex));
            poseMatrix.transformPosition(position, pos);
            builder.addVertex(pos.x(), pos.y(), pos.z(), vertexColor, UVPair.unpackU(packedUv), UVPair.unpackV(packedUv), overlayLight, light,
                  normal.x(), normal.y(), normal.z());
        }
    }

    @Override
    public boolean shouldRender(TRANSMITTER tile, Vec3 camera) {
        return shouldRenderTransmitter(tile, camera) && super.shouldRender(tile, camera);
    }

    protected boolean shouldRenderTransmitter(TRANSMITTER tile, Vec3 camera) {
        return !MekanismConfig.client.opaqueTransmitters.get();
    }

    private record ContentsModelData(List<String> visible, TextureAtlasSprite icon) {
    }
}