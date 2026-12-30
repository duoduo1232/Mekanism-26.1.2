package mekanism.client.render.lib.effect;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import mekanism.client.render.MekanismRenderType;
import mekanism.common.lib.effect.CustomEffect;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public class BillboardingEffectRenderer {

    private BillboardingEffectRenderer() {
    }

    public static void submit(BillboardRenderData effect, CameraRenderState camera, SubmitNodeCollector nodeCollector, PoseStack poseStack, int renderTick) {
        RenderType renderType = MekanismRenderType.SPS.apply(effect.texture());
        nodeCollector.submitCustomGeometry(poseStack, renderType, (pose, buffer) -> renderQuad(effect, camera, buffer, pose.pose(), renderTick));
    }

    public static void render(CustomEffect effect, CameraRenderState camera, MultiBufferSource renderer, PoseStack poseStack, int renderTick, float partialTick) {
        BillboardRenderData data = BillboardRenderData.from(effect, partialTick);
        RenderType renderType = MekanismRenderType.SPS.apply(data.texture());
        VertexConsumer buffer = renderer.getBuffer(renderType);
        renderQuad(data, camera, buffer, poseStack.last().pose(), renderTick);
    }

    private static void renderQuad(BillboardRenderData effect, CameraRenderState camera, VertexConsumer buffer, Matrix4f matrix, int renderTick) {
        int gridSize = effect.gridSize();

        int tick = Math.floorMod(renderTick, gridSize * gridSize);
        int xIndex = tick % gridSize;
        int yIndex = tick / gridSize;
        float spriteSize = 1F / gridSize;
        Vector3f[] vertexPos = {new Vector3f(1.0F, -1.0F, 0.0F), new Vector3f(1.0F, 1.0F, 0.0F),
                                new Vector3f(-1.0F, 1.0F, 0.0F), new Vector3f(-1.0F, -1.0F, 0.0F)};
        Vec3 pos = effect.pos();
        for (Vector3f vector3f : vertexPos) {
            vector3f.rotate(camera.orientation);
            vector3f.mul(effect.scale());
            vector3f.add((float) pos.x(), (float) pos.y(), (float) pos.z());
        }

        int argb = effect.argb();
        float minU = xIndex * spriteSize;
        float maxU = minU + spriteSize;
        float minV = yIndex * spriteSize;
        float maxV = minV + spriteSize;

        buffer.addVertex(matrix, vertexPos[0].x(), vertexPos[0].y(), vertexPos[0].z())
              .setUv(minU, maxV)
              .setColor(argb);
        buffer.addVertex(matrix, vertexPos[1].x(), vertexPos[1].y(), vertexPos[1].z())
              .setUv(maxU, maxV)
              .setColor(argb);
        buffer.addVertex(matrix, vertexPos[2].x(), vertexPos[2].y(), vertexPos[2].z())
              .setUv(maxU, minV)
              .setColor(argb);
        buffer.addVertex(matrix, vertexPos[3].x(), vertexPos[3].y(), vertexPos[3].z())
              .setUv(minU, minV)
              .setColor(argb);
    }

    public record BillboardRenderData(Identifier texture, int gridSize, Vec3 pos, float scale, int argb) {

        public static BillboardRenderData from(CustomEffect effect, float partialTick) {
            return new BillboardRenderData(effect.getTexture(), effect.getTextureGridSize(), effect.getPos(partialTick), effect.getScale(), effect.getColor().argb());
        }
    }
}