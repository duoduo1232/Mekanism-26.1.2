package mekanism.client.gui.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2f;
import org.jspecify.annotations.Nullable;

public record ColoredBlitRenderState(
      RenderPipeline pipeline,
      TextureSetup textureSetup,
      Matrix3x2f pose,
      int x0,
      int y0,
      int x1,
      int y1,
      float u0,
      float u1,
      float v0,
      float v1,
      int topLeftColor,
      int topRightColor,
      int bottomLeftColor,
      int bottomRightColor,
      @Nullable ScreenRectangle scissorArea,
      @Nullable ScreenRectangle bounds
) implements GuiElementRenderState {

    public ColoredBlitRenderState(RenderPipeline pipeline, TextureSetup textureSetup, Matrix3x2f pose, int x0, int y0, int x1, int y1, float u0, float u1, float v0,
          float v1, int topLeftColor, int topRightColor, int bottomLeftColor, int bottomRightColor, @Nullable ScreenRectangle scissorArea) {
        this(pipeline, textureSetup, pose, x0, y0, x1, y1, u0, u1, v0, v1, topLeftColor, topRightColor, bottomLeftColor, bottomRightColor, scissorArea,
              getBounds(x0, y0, x1, y1, pose, scissorArea));
    }

    @Override
    public void buildVertices(VertexConsumer vertexConsumer) {
        vertexConsumer.addVertexWith2DPose(pose, x0, y0).setUv(u0, v0).setColor(topLeftColor);
        vertexConsumer.addVertexWith2DPose(pose, x0, y1).setUv(u0, v1).setColor(bottomLeftColor);
        vertexConsumer.addVertexWith2DPose(pose, x1, y1).setUv(u1, v1).setColor(bottomRightColor);
        vertexConsumer.addVertexWith2DPose(pose, x1, y0).setUv(u1, v0).setColor(topRightColor);
    }

    @Nullable
    private static ScreenRectangle getBounds(int x0, int y0, int x1, int y1, Matrix3x2f pose, @Nullable ScreenRectangle scissorArea) {
        ScreenRectangle bounds = new ScreenRectangle(x0, y0, x1 - x0, y1 - y0).transformMaxBounds(pose);
        return scissorArea != null ? scissorArea.intersection(bounds) : bounds;
    }
}
