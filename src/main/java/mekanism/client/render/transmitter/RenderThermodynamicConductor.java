package mekanism.client.render.transmitter;

import com.mojang.blaze3d.vertex.PoseStack;
import mekanism.client.render.MekanismRenderer;
import mekanism.client.render.transmitter.TransmitterRenderState.ConductorRenderState;
import mekanism.common.base.ProfilerConstants;
import mekanism.common.content.network.transmitter.ThermodynamicConductor;
import mekanism.common.tile.transmitter.TileEntityThermodynamicConductor;
import mekanism.common.util.HeatUtils;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

public class RenderThermodynamicConductor extends RenderTransmitterBase<TileEntityThermodynamicConductor, ConductorRenderState> {

    public RenderThermodynamicConductor(BlockEntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ConductorRenderState createRenderState() {
        return new ConductorRenderState();
    }

    @Override
    public void extractRenderState(TileEntityThermodynamicConductor conductor, ConductorRenderState state, float partialTick, Vec3 cameraPosition,
          ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        super.extractRenderState(conductor, state, partialTick, cameraPosition, breakProgress);
        ThermodynamicConductor transmitter = conductor.getTransmitter();
        state.tempColor = HeatUtils.getColorFromTemp(transmitter.getTemperature(), transmitter.getBaseColor()).argb();
        extractConnectionContents(conductor, state);
    }

    @Override
    public void submit(ConductorRenderState state, PoseStack poseStack, SubmitNodeCollector nodeCollector, CameraRenderState camera) {
        if (MekanismRenderer.heatIcon != null) {
            poseStack.pushPose();
            poseStack.translate(0.5, 0.5, 0.5);
            renderModel(poseStack, nodeCollector, Sheets.translucentBlockSheet(), state.tempColor, LightCoordsUtil.FULL_BRIGHT,
                  OverlayTexture.NO_OVERLAY, MekanismRenderer.heatIcon, state.connectionContents);
            poseStack.popPose();
        }
    }

    @Override
    protected String getProfilerSection() {
        return ProfilerConstants.THERMODYNAMIC_CONDUCTOR;
    }
}