package mekanism.client.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import mekanism.common.Mekanism;
import net.minecraft.client.renderer.RenderPipelines;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;

@EventBusSubscriber(modid = Mekanism.MODID, value = Dist.CLIENT)
public class MekanismShaders {

    public static final RenderPipeline MEKASUIT = RenderPipeline.builder(RenderPipelines.ENTITY_SNIPPET)
          .withLocation(Mekanism.rl("pipeline/mekasuit"))
          .withVertexShader(Mekanism.rl("core/rendertype_mekasuit"))
          .withFragmentShader(Mekanism.rl("core/rendertype_mekasuit"))
          .withSampler("Sampler1")
          .build();

    //Merge of position_tex_color and rendertype_lightning
    public static final RenderPipeline SPS = RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
          .withLocation(Mekanism.rl("pipeline/sps"))
          .withVertexShader(Mekanism.rl("core/rendertype_sps"))
          .withFragmentShader(Mekanism.rl("core/rendertype_sps"))
          .withSampler("Sampler0")
          .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
          .withVertexFormat(DefaultVertexFormat.POSITION_TEX_COLOR, Mode.QUADS)
          .withDepthStencilState(DepthStencilState.DEFAULT)
          .build();

    //Copy of position_tex_color with support for fog
    public static final RenderPipeline FLAME = RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
          .withLocation(Mekanism.rl("pipeline/flame"))
          .withVertexShader(Mekanism.rl("core/rendertype_flame"))
          .withFragmentShader(Mekanism.rl("core/rendertype_flame"))
          .withSampler("Sampler0")
          .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
          .withVertexFormat(DefaultVertexFormat.POSITION_TEX_COLOR, Mode.QUADS)
          .withDepthStencilState(DepthStencilState.DEFAULT)
          .build();

    @SubscribeEvent
    public static void registerRenderPipelines(RegisterRenderPipelinesEvent event) {
        event.registerPipeline(MEKASUIT);
        event.registerPipeline(SPS);
        event.registerPipeline(FLAME);
    }
}
