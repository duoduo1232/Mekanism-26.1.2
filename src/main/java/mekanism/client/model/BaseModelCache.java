package mekanism.client.model;

import it.unimi.dsi.fastutil.objects.Object2BooleanOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.renderer.block.dispatch.BlockModelRotation;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.client.resources.model.ModelDebugName;
import net.minecraft.client.resources.model.ResolvedModel;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.resources.model.sprite.MaterialBaker;
import net.minecraft.client.resources.model.sprite.TextureSlots;
import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextKeySet;
import net.minecraft.util.context.ContextMap;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.NeoForgeModelProperties;
import net.neoforged.neoforge.client.model.obj.ObjGeometry;
import net.neoforged.neoforge.client.model.obj.ObjLoader;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;
import org.jspecify.annotations.Nullable;

public class BaseModelCache {

    private final Map<Identifier, MekanismModelData> modelMap = new Object2ObjectOpenHashMap<>();

    private final String modid;

    protected BaseModelCache(String modid) {
        this.modid = modid;
    }

    private Identifier rl(String path) {
        return Identifier.fromNamespaceAndPath(modid, path);
    }

    public void onBake(ModelEvent.BakingCompleted evt) {
        for (MekanismModelData m : modelMap.values()) {
            m.reload(evt);
        }
    }

    public void setup(ModelEvent.RegisterStandalone event) {
        for (MekanismModelData mekanismModelData : modelMap.values()) {
            mekanismModelData.setup(event);
        }
    }

    protected OBJModelData registerOBJ(String path) {
        return registerOBJ(rl(path));
    }

    protected OBJModelData registerOBJ(Identifier rl) {
        return register(rl, OBJModelData::new);
    }

    protected BlockStateModelPartHelper registerJSON(String path) {
        return registerJSON(rl(path));
    }

    protected BlockStateModelPartHelper registerJSON(Identifier rl) {
        return register(rl, BlockStateModelPartHelper::new);
    }

    protected <DATA extends MekanismModelData> DATA register(Identifier rl, Function<Identifier, DATA> creator) {
        DATA data = creator.apply(rl);
        modelMap.put(rl, data);
        return data;
    }

    public static class MekanismModelData implements ModelDebugName {

        //protected IUnbakedGeometry<?> model;

        protected final Identifier rl;
        //protected final StandaloneModelKey<T> mrl;
        //private final Map<IGeometryBakingContext, BakedModel> bakedMap = new Object2ObjectOpenHashMap<>();

        protected MekanismModelData(Identifier rl) {
            this.rl = rl;
            //this.mrl = new StandaloneModelKey<>(this);//ModelResourceLocation.standalone(rl);
        }

        @Override
        public String debugName() {
            return rl.toString();
        }

        protected void reload(ModelEvent.BakingCompleted evt) {
            //bakedMap.clear();
        }

        protected void setup(ModelEvent.RegisterStandalone event) {
        }

        /*public BakedModel bake(IGeometryBakingContext config) {
            BakedModel bakedModel = bakedMap.get(config);
            if (bakedModel == null) {
                ModelBaker baker = Minecraft.getInstance().getModelManager().getModelBakery().new ModelBakerImpl(
                      (modelLoc, material) -> material.sprite(),
                      mrl
                );
                bakedModel = model.bake(config, baker, Material::sprite, BlockModelRotation.X0_Y0, ItemOverrides.EMPTY);
                bakedMap.put(config, bakedModel);
            }
            return bakedModel;
        }

        public IUnbakedGeometry<?> getModel() {
            return model;
        }*/
    }

    public static class OBJModelData extends MekanismModelData {

        @Nullable
        private ObjGeometry model;

        protected OBJModelData(Identifier rl) {
            super(rl);
        }

        @Override
        protected void reload(ModelEvent.BakingCompleted evt) {
            super.reload(evt);
            model = ObjLoader.INSTANCE.loadGeometry(new ObjGeometry.Settings(rl, true, useDiffuseLighting(), true, true, null));
        }

        @Nullable
        public ObjGeometry getModel() {
            return model;
        }

        private static final ContextKeySet PART_VISIBILITY_KEY_SET = new ContextKeySet.Builder()
              .required(NeoForgeModelProperties.PART_VISIBILITY)
              .build();

        public List<BakedQuad> bakeQuads(Collection<String> visibleParts, TextureAtlasSprite sprite) {
            ObjGeometry geometry = this.model;
            if (geometry == null) {
                return Collections.emptyList();
            }
            Map<String, Boolean> visibilityMap = new Object2BooleanOpenHashMap<>();
            for (String component : geometry.getConfigurableComponentNames()) {
                visibilityMap.put(component, visibleParts.contains(component));
            }
            ContextMap additionalProperties = new ContextMap.Builder()
                  .withParameter(NeoForgeModelProperties.PART_VISIBILITY, visibilityMap)
                  .create(PART_VISIBILITY_KEY_SET);
            Material.Baked bakedMaterial = new Material.Baked(sprite, false);
            MaterialBaker materialBaker = new MaterialBaker() {
                @Override
                public Material.Baked get(Material material, ModelDebugName name) {
                    return bakedMaterial;
                }

                @Override
                public Material.Baked reportMissingReference(String reference, ModelDebugName name) {
                    return bakedMaterial;
                }
            };
            ModelBaker.Interner interner = new ModelBakery.InternerImpl();
            ModelBaker baker = new ModelBaker() {
                @Override
                public ResolvedModel getModel(Identifier location) {
                    throw new UnsupportedOperationException("Standalone OBJ baking does not support model dependencies: " + location);
                }

                @Override
                public BlockStateModelPart missingBlockModelPart() {
                    throw new UnsupportedOperationException("Standalone OBJ baking does not provide missing block model part");
                }

                @Override
                public MaterialBaker materials() {
                    return materialBaker;
                }

                @Override
                public Interner interner() {
                    return interner;
                }

                @Override
                public <T> T compute(SharedOperationKey<T> key) {
                    return key.compute(this);
                }
            };
            QuadCollection baked = geometry.bake(TextureSlots.EMPTY, baker, BlockModelRotation.IDENTITY, this, additionalProperties);
            return baked.getAll();
        }

        protected boolean useDiffuseLighting() {
            return true;
        }
    }

    public static class BlockStateModelPartHelper extends MekanismModelData {

        //this is a list due to SubmitNodeCollector wanting a list
        private List<BlockStateModelPart> bakedModel = Collections.emptyList();
        private final StandaloneModelKey<BlockStateModelPart> key;

        private BlockStateModelPartHelper(Identifier rl) {
            super(rl);
            key = new StandaloneModelKey<>(this);
        }

        @Override
        protected void reload(ModelEvent.BakingCompleted evt) {
            super.reload(evt);
            BlockStateModelPart modelPart = evt.getBakingResult().standaloneModels().get(key);
            bakedModel = modelPart == null ? Collections.emptyList() : List.of(modelPart);
        }

        @Override
        protected void setup(ModelEvent.RegisterStandalone event) {
            event.register(key, SimpleUnbakedStandaloneModel.simpleModelWrapper(rl));
        }

        public List<BlockStateModelPart> getBakedModel() {
            return bakedModel;
        }
    }
}
