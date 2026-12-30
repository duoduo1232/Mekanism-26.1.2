package mekanism.client.gui.render;

import mekanism.client.model.robit.RobitSkinManager.BakeResult;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import org.joml.Matrix3x2f;
import org.joml.Quaternionf;
import org.jspecify.annotations.Nullable;

public record RobitSkinGuiRenderState(
      BakeResult model,
      Quaternionf rotation,
      Matrix3x2f pose,
      int x0,
      int y0,
      int x1,
      int y1,
      float scale,
      @Nullable ScreenRectangle scissorArea,
      @Nullable ScreenRectangle bounds
) implements PictureInPictureRenderState {

    public RobitSkinGuiRenderState(BakeResult model, Quaternionf rotation, Matrix3x2f pose, int x0, int y0, int x1, int y1, float scale,
          @Nullable ScreenRectangle scissorArea) {
        this(model, rotation, pose, x0, y0, x1, y1, scale, scissorArea, getBounds(x0, y0, x1, y1, pose, scissorArea));
    }

    @Nullable
    private static ScreenRectangle getBounds(int x0, int y0, int x1, int y1, Matrix3x2f pose, @Nullable ScreenRectangle scissorArea) {
        ScreenRectangle bounds = new ScreenRectangle(x0, y0, x1 - x0, y1 - y0).transformMaxBounds(pose);
        return scissorArea != null ? scissorArea.intersection(bounds) : bounds;
    }
}
