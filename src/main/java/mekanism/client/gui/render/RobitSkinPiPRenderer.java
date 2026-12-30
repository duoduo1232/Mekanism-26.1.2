package mekanism.client.gui.render;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import mekanism.client.render.entity.RenderRobit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;

public class RobitSkinPiPRenderer extends PictureInPictureRenderer<RobitSkinGuiRenderState> {

    public RobitSkinPiPRenderer(MultiBufferSource.BufferSource bufferSource) {
        super(bufferSource);
    }

    @Override
    public Class<RobitSkinGuiRenderState> getRenderStateClass() {
        return RobitSkinGuiRenderState.class;
    }

    @Override
    protected void renderToTexture(RobitSkinGuiRenderState state, PoseStack poseStack) {
        Minecraft.getInstance().gameRenderer.getLighting().setupFor(Lighting.Entry.ITEMS_FLAT);
        poseStack.mulPose(Axis.ZP.rotationDegrees(180));
        poseStack.mulPose(state.rotation());
        poseStack.translate(-0.5F, 0.0F, -0.5F);
        FeatureRenderDispatcher featureRenderDispatcher = Minecraft.getInstance().gameRenderer.getFeatureRenderDispatcher();
        RenderRobit.submitRobitSkin(state.model(), poseStack, featureRenderDispatcher.getSubmitNodeStorage(), OverlayTexture.NO_OVERLAY, LightCoordsUtil.FULL_BRIGHT, 0);
        featureRenderDispatcher.renderAllFeatures();
    }

    @Override
    protected float getTranslateY(int height, int guiScale) {
        return height * 0.8F;
    }

    @Override
    protected String getTextureLabel() {
        return "robit skin";
    }
}
