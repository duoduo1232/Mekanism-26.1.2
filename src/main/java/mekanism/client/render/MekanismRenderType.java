package mekanism.client.render;

import java.util.function.Function;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

public class MekanismRenderType {

    public static final RenderType MEK_LIGHTNING = RenderTypes.lightning();

    public static final Function<Identifier, RenderType> STANDARD = RenderTypes::entityCutout;
    public static final Function<Identifier, RenderType> STANDARD_TRANSLUCENT_TARGET = RenderTypes::entityTranslucent;
    public static final Function<Identifier, RenderType> ALARM = RenderTypes::entityTranslucent;
    //Similar to mekStandard but blurs the texture
    public static final Function<Identifier, RenderType> JETPACK_GLASS = RenderTypes::entityTranslucent;

    public static final Function<Identifier, RenderType> BLADE = RenderTypes::entityTranslucent;

    public static final Function<Identifier, RenderType> FLAME = RenderTypes::entityTranslucent;

    public static final Function<Identifier, RenderType> NUTRITIONAL_PARTICLE_ATLAS = Util.memoize(MekanismRenderType::createNutritionalParticle);

    public static final RenderType NUTRITIONAL_PARTICLE = NUTRITIONAL_PARTICLE_ATLAS.apply(TextureAtlas.LOCATION_ITEMS);

    public static final RenderType MEKASUIT = RenderType.create("mekasuit",
          RenderSetup.builder(RenderPipelines.ENTITY_SOLID)
                .withTexture("Sampler0", TextureAtlas.LOCATION_BLOCKS)
                .useLightmap()
                .useOverlay()
                .affectsCrumbling()
                .bufferSize(131_072)
                .createRenderSetup()
    );

    public static final Function<Identifier, RenderType> SPS = Util.memoize(resourceLocation -> RenderType.create("mek_sps",
          RenderSetup.builder(MekanismShaders.SPS)
                .withTexture("Sampler0", resourceLocation)
                .sortOnUpload()
                .createRenderSetup()
    ));

    private static RenderType createNutritionalParticle(Identifier atlasLocation) {
        return RenderType.create("mek_nutritional_particle",
              RenderSetup.builder(RenderPipelines.TRANSLUCENT_PARTICLE)
                    .withTexture("Sampler0", atlasLocation)
                    .useLightmap()
                    .sortOnUpload()
                    .createRenderSetup()
        );
    }
}