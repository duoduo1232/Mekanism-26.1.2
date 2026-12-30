package mekanism.tools.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import mekanism.client.render.armor.ICustomArmor;
import mekanism.tools.common.MekanismTools;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.util.CommonColors;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;

public final class GlowArmor implements ICustomArmor {

    public static final GlowArmor INSTANCE = new GlowArmor();

    private static final Identifier LAYER_1_TEXTURE = MekanismTools.rl("textures/models/armor/refined_glowstone_layer_1.png");
    private static final Identifier LAYER_2_TEXTURE = MekanismTools.rl("textures/models/armor/refined_glowstone_layer_2.png");

    private GlowArmor() {
    }

    @Override
    public <STATE extends HumanoidRenderState> void render(HumanoidModel<STATE> baseModel, PoseStack poseStack, SubmitNodeCollector nodeCollector, int lightCoords,
          STATE state, ItemStack stack) {
        Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
        Identifier texture = equippable != null && equippable.slot() == EquipmentSlot.LEGS ? LAYER_2_TEXTURE : LAYER_1_TEXTURE;
        nodeCollector.order(1).submitModel(
              baseModel,
              state,
              poseStack,
              RenderTypes.armorCutoutNoCull(texture),
              LightCoordsUtil.FULL_BRIGHT,
              OverlayTexture.NO_OVERLAY,
              CommonColors.WHITE,
              null,
              state.outlineColor,
              null
        );
        if (stack.hasFoil()) {
            nodeCollector.order(2).submitModel(
                  baseModel,
                  state,
                  poseStack,
                  RenderTypes.armorEntityGlint(),
                  LightCoordsUtil.FULL_BRIGHT,
                  OverlayTexture.NO_OVERLAY,
                  CommonColors.WHITE,
                  null,
                  state.outlineColor,
                  null
            );
        }
    }
}