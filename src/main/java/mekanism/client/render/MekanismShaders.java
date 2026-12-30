package mekanism.client.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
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

    @SubscribeEvent
    public static void registerRenderPipelines(RegisterRenderPipelinesEvent event) {
        event.registerPipeline(MEKASUIT);
    }
}
