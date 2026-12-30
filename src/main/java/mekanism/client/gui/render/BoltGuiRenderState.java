package mekanism.client.gui.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import mekanism.client.render.lib.effect.BoltRenderer.BoltGuiQuads;
import mekanism.common.Mekanism;
import mekanism.common.lib.effect.BoltEffect.BoltQuads;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3x2f;
import org.jspecify.annotations.Nullable;

public record BoltGuiRenderState(
      Matrix3x2f pose,
      List<BoltGuiQuads> batches,
      @Nullable ScreenRectangle scissorArea,
      @Nullable ScreenRectangle bounds
) implements GuiElementRenderState {

    public static final RenderPipeline GUI_LIGHTNING = RenderPipeline.builder(RenderPipelines.GUI_SNIPPET)
          .withLocation(Mekanism.rl("pipeline/gui_lightning"))
          .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
          .build();

    public BoltGuiRenderState(Matrix3x2f pose, List<BoltGuiQuads> batches, int x0, int y0, int x1, int y1, @Nullable ScreenRectangle scissorArea) {
        this(pose, batches, scissorArea, getBounds(x0, y0, x1, y1, pose, scissorArea));
    }

    @Override
    public RenderPipeline pipeline() {
        return GUI_LIGHTNING;
    }

    @Override
    public TextureSetup textureSetup() {
        return TextureSetup.noTexture();
    }

    @Override
    public void buildVertices(VertexConsumer vertexConsumer) {
        for (BoltGuiQuads batch : batches) {
            List<BoltQuads> quads = batch.quads();
            int color = batch.color();
            for (int i = batch.start(); i < batch.end(); i++) {
                for (Vec3 v : quads.get(i).getVecs()) {
                    vertexConsumer.addVertexWith2DPose(pose, (float) v.x, (float) v.y).setColor(color);
                }
            }
        }
    }

    @Nullable
    private static ScreenRectangle getBounds(int x0, int y0, int x1, int y1, Matrix3x2f pose, @Nullable ScreenRectangle scissorArea) {
        ScreenRectangle bounds = new ScreenRectangle(x0, y0, x1 - x0, y1 - y0).transformMaxBounds(pose);
        return scissorArea != null ? scissorArea.intersection(bounds) : bounds;
    }
}
