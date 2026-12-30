package mekanism.client.gui.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.util.Mth;
import org.joml.Matrix3x2f;
import org.jspecify.annotations.Nullable;

public record TorusGuiRenderState(
      Matrix3x2f pose,
      float startAngle,
      float sizeAngle,
      float inner,
      float outer,
      int color,
      @Nullable ScreenRectangle scissorArea,
      @Nullable ScreenRectangle bounds
) implements GuiElementRenderState {

    private static final float DRAWS = 300F;

    public TorusGuiRenderState(Matrix3x2f pose, float startAngle, float sizeAngle, float inner, float outer, int color, @Nullable ScreenRectangle scissorArea) {
        this(pose, startAngle, sizeAngle, inner, outer, color, scissorArea, getBounds(outer, pose, scissorArea));
    }

    @Override
    public RenderPipeline pipeline() {
        return RenderPipelines.GUI;
    }

    @Override
    public TextureSetup textureSetup() {
        return TextureSetup.noTexture();
    }

    @Override
    public void buildVertices(VertexConsumer vertexConsumer) {
        int segments = Math.max(1, Mth.ceil(DRAWS * (Math.abs(sizeAngle) / 360F)));
        float prevAngle = Mth.DEG_TO_RAD * startAngle;
        float prevCos = Mth.cos(prevAngle);
        float prevSin = Mth.sin(prevAngle);
        for (int i = 1; i <= segments; i++) {
            float nextAngle = Mth.DEG_TO_RAD * (startAngle + sizeAngle * (i / (float) segments));
            float nextCos = Mth.cos(nextAngle);
            float nextSin = Mth.sin(nextAngle);

            vertexConsumer.addVertexWith2DPose(pose, outer * prevCos, outer * prevSin).setColor(color);
            vertexConsumer.addVertexWith2DPose(pose, inner * prevCos, inner * prevSin).setColor(color);
            vertexConsumer.addVertexWith2DPose(pose, inner * nextCos, inner * nextSin).setColor(color);
            vertexConsumer.addVertexWith2DPose(pose, outer * nextCos, outer * nextSin).setColor(color);

            prevCos = nextCos;
            prevSin = nextSin;
        }
    }

    @Nullable
    private static ScreenRectangle getBounds(float outer, Matrix3x2f pose, @Nullable ScreenRectangle scissorArea) {
        int radius = Mth.ceil(outer);
        ScreenRectangle bounds = new ScreenRectangle(-radius, -radius, radius * 2, radius * 2).transformMaxBounds(pose);
        return scissorArea != null ? scissorArea.intersection(bounds) : bounds;
    }
}
