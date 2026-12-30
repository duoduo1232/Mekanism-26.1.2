package mekanism.client.render.tileentity;

import com.google.common.primitives.Ints;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import mekanism.client.model.MekanismModelCache;
import mekanism.client.render.MekanismRenderType;
import mekanism.client.render.MekanismRenderer;
import mekanism.client.render.MekanismRenderer.FluidTextureType;
import mekanism.client.render.ModelRenderer;
import mekanism.client.render.RenderResizableCuboid;
import mekanism.client.render.tileentity.RenderNutritionalLiquifier.LiquifierRenderState;
import mekanism.common.base.ProfilerConstants;
import mekanism.common.tile.machine.TileEntityNutritionalLiquifier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.Material.Baked;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.util.CommonColors;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

public class RenderNutritionalLiquifier extends MekanismTileEntityRenderer<TileEntityNutritionalLiquifier, LiquifierRenderState> {

    private static final Map<TileEntityNutritionalLiquifier, PseudoParticleData> particles = new WeakHashMap<>();
    private static final int stages = 40;
    private static final float BLADE_SPEED = 25F;
    private static final float ROTATE_SPEED = 10F;

    private final ItemModelResolver itemModelResolver;

    public RenderNutritionalLiquifier(Context context) {
        super(context);
        this.itemModelResolver = context.itemModelResolver();
    }

    @Override
    public LiquifierRenderState createRenderState() {
        return new LiquifierRenderState();
    }

    @Override
    public void extractRenderState(TileEntityNutritionalLiquifier liquifier, LiquifierRenderState state, float partialTick, Vec3 cameraPosition,
          ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        super.extractRenderState(liquifier, state, partialTick, cameraPosition, breakProgress);
        if (!liquifier.fluidTank.isEmpty()) {
            FluidResource paste = liquifier.fluidTank.resource();
            float fluidScale = liquifier.fluidTank.amountAsLong() / (float) liquifier.fluidTank.capacityAsLong(paste);
            state.pasteTint = MekanismRenderer.getColorARGB(paste, fluidScale);
            state.stage = ModelRenderer.getStage(paste, stages, fluidScale);
            state.pasteTexture = MekanismRenderer.getSinglePicker(MekanismRenderer.getFluidTexture(paste, FluidTextureType.STILL));
        } else {
            state.stage = 0;
            state.pasteTexture = null;
        }
        state.active = liquifier.getActive();
        long gameTime = liquifier.getGameTime();
        if (state.active) {
            state.bladeRotation = ((gameTime + partialTick) * BLADE_SPEED) % 360;
            state.itemRotation = ((gameTime + partialTick) * ROTATE_SPEED) % 360;
        }
        ItemStack stack = liquifier.getRenderStack();
        if (!stack.isEmpty()) {
            int seed = Ints.saturatedCast(state.blockPos.asLong());
            this.itemModelResolver.updateForTopItem(state.item, stack, ItemDisplayContext.GROUND, liquifier.getLevel(), null, seed);
        } else {
            state.item.clear();
        }
        ParticleStatus particleStatus = Minecraft.getInstance().options.particles().get();
        if (state.active && !state.item.isEmpty() && particleStatus != ParticleStatus.MINIMAL) {
            PseudoParticleData pseudoParticles = particles.computeIfAbsent(liquifier, t -> new PseudoParticleData());
            Level level = liquifier.getLevel();
            if (level != null && isTickingNormally(liquifier)) {
                //Don't add or advance particles if the game is paused
                if (pseudoParticles.lastTick != gameTime) {
                    pseudoParticles.lastTick = gameTime;
                    pseudoParticles.particles.removeIf(PseudoParticle::tick);
                    int rate = particleStatus == ParticleStatus.DECREASED ? 10 : 3;
                    if (gameTime % rate == 0) {
                        pseudoParticles.particles.add(new PseudoParticle(state.item, level.getRandom()));
                    }
                }
            }
            if (pseudoParticles.particles.isEmpty()) {
                state.particles = Collections.emptyList();
            } else {
                List<ParticleRenderState> snapshots = new ArrayList<>(pseudoParticles.particles.size());
                for (PseudoParticle particle : pseudoParticles.particles) {
                    snapshots.add(particle.snapshot(partialTick));
                }
                state.particles = snapshots;
            }
        } else {
            particles.remove(liquifier);
            state.particles = Collections.emptyList();
        }
    }

    @Override
    public void submit(LiquifierRenderState state, PoseStack poseStack, SubmitNodeCollector nodeCollector, CameraRenderState camera) {
        if (state.stage != 0 && state.pasteTexture != null) {
            RenderResizableCuboid.renderCube(RenderResizableCuboid.SideRender.NOT_DOWN, 0.001F, 0.313F, 0.001F, 0.999F, 0.313F + 0.624F * (state.stage / (float) stages), 0.999F, poseStack, Sheets.translucentBlockSheet(), nodeCollector, state.pasteTint, state.lightCoords, OverlayTexture.NO_OVERLAY, RenderResizableCuboid.FaceDisplay.FRONT, camera.pos, Vec3.atLowerCornerOf(state.blockPos), state.pasteTexture);
        }
        if (state.active) {
            //Render the blade at the correct rotation if we are active
            poseStack.pushPose();
            poseStack.translate(0.5, 0.5, 0.5);
            poseStack.mulPose(Axis.YP.rotationDegrees(state.bladeRotation));
            poseStack.translate(-0.5, -0.5, -0.5);
            nodeCollector.submitBlockModel(
                  poseStack,
                  Sheets.cutoutBlockSheet(),
                  MekanismModelCache.INSTANCE.LIQUIFIER_BLADE.getBakedModel(),
                  BlockModelRenderState.EMPTY_TINTS,
                  state.lightCoords,
                  OverlayTexture.NO_OVERLAY,
                  0//No outline
            );
            poseStack.popPose();
        }
        //Render the item and particles
        if (!state.item.isEmpty()) {
            poseStack.pushPose();
            poseStack.translate(0.5, 0.6, 0.5);
            if (state.active) {
                //Make the item rotate if the liquifier is active
                poseStack.mulPose(Axis.YP.rotationDegrees(state.itemRotation));
            }
            state.item.submit(poseStack, nodeCollector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();
            if (!state.particles.isEmpty()) {
                poseStack.pushPose();
                poseStack.translate(0.5, 0.55, 0.5);
                Identifier atlasLocation = state.particles.getFirst().atlasLocation();
                RenderType particleRenderType = TextureAtlas.LOCATION_ITEMS.equals(atlasLocation)
                      ? MekanismRenderType.NUTRITIONAL_PARTICLE
                      : MekanismRenderType.NUTRITIONAL_PARTICLE_ATLAS.apply(atlasLocation);
                Quaternionf orientation = new Quaternionf(camera.orientation);
                int light = state.lightCoords;
                List<ParticleRenderState> renderParticles = state.particles;
                nodeCollector.submitCustomGeometry(poseStack, particleRenderType, (pose, buffer) -> {
                    Matrix4f matrix4f = pose.pose();
                    for (ParticleRenderState particle : renderParticles) {
                        particle.render(matrix4f, buffer, orientation, light);
                    }
                });
                poseStack.popPose();
            }
        }
    }

    @Override
    protected String getProfilerSection() {
        return ProfilerConstants.NUTRITIONAL_LIQUIFIER;
    }

    public static class LiquifierRenderState extends BlockEntityRenderState {

        public final ItemStackRenderState item = new ItemStackRenderState();
        public float bladeRotation;
        public float itemRotation;
        public boolean active;
        public int pasteTint = CommonColors.WHITE;
        public RenderResizableCuboid.@Nullable TexturePicker pasteTexture;
        public int stage;
        public List<ParticleRenderState> particles = Collections.emptyList();
    }

    public record ParticleRenderState(Identifier atlasLocation, float x, float y, float z, float quadSize, float minU, float maxU, float minV, float maxV) {

        private void render(Matrix4f poseStack, VertexConsumer buffer, Quaternionf quaternion, int light) {
            renderVertex(poseStack, buffer, quaternion, 1.0F, -1.0F, maxU, maxV, light);
            renderVertex(poseStack, buffer, quaternion, 1.0F, 1.0F, maxU, minV, light);
            renderVertex(poseStack, buffer, quaternion, -1.0F, 1.0F, minU, minV, light);
            renderVertex(poseStack, buffer, quaternion, -1.0F, -1.0F, minU, maxV, light);
        }

        private void renderVertex(Matrix4f poseStack, VertexConsumer buffer, Quaternionf quaternion, float xOffset, float yOffset, float u, float v, int light) {
            Vector3f vector3f = new Vector3f(xOffset, yOffset, 0.0F).rotate(quaternion).mul(quadSize).add(x, y, z);
            buffer.addVertex(poseStack, vector3f.x(), vector3f.y(), vector3f.z())
                  .setUv(u, v)
                  .setColor(CommonColors.WHITE)
                  .setLight(light);
        }
    }

    private static class PseudoParticleData {

        private final List<PseudoParticle> particles = new ArrayList<>();
        private long lastTick;
    }

    private static class PseudoParticle {

        private static final AABB INITIAL_AABB = new AABB(0.0D, 0.0D, 0.0D, 0.0D, 0.0D, 0.0D);

        private final TextureAtlasSprite sprite;
        private final float quadSize;
        private final float uo;
        private final float vo;
        protected double xo;
        protected double yo;
        protected double zo;
        protected double x;
        protected double y;
        protected double z;
        protected double xd;
        protected double yd;
        protected double zd;
        protected int lifetime;
        protected int age;
        protected float gravity;

        private AABB bb = INITIAL_AABB;
        protected float bbWidth = 0.6F;
        protected float bbHeight = 1.8F;

        protected PseudoParticle(ItemStackRenderState item, RandomSource random) {
            //Particle Constructor
            setSize(0.2F, 0.2F);
            this.x = (random.nextFloat() - 0.5D) * 0.3D;
            this.y = (random.nextFloat() - 0.5D) * 0.3D;
            this.z = (random.nextFloat() - 0.5D) * 0.3D;
            this.xo = x;
            this.yo = y;
            this.zo = z;
            this.lifetime = (int) (4.0F / (random.nextFloat() * 0.9F + 0.1F));

            //Particle Constructor that takes speed
            this.xd = (Math.random() * 2.0D - 1.0D) * 0.4;
            this.yd = (Math.random() * 2.0D - 1.0D) * 0.4;
            this.zd = (Math.random() * 2.0D - 1.0D) * 0.4;
            float f = (float) (Math.random() + Math.random() + 1.0D) * 0.15F;
            float f1 = (float) Mth.length(xd, yd, zd);
            this.xd = (this.xd / f1) * f * 0.4;
            this.yd = (this.yd / f1) * f * 0.4 + 0.1;
            this.zd = (this.zd / f1) * f * 0.4;

            //BreakingItemParticle Constructor
            Baked itemSprite = item.pickParticleMaterial(random);
            sprite = itemSprite == null ? Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.ITEMS).missingSprite() : itemSprite.sprite();
            this.gravity = 1.0F;
            this.quadSize = 0.1F * (random.nextFloat() * 0.5F + 0.5F);
            this.uo = random.nextFloat() * 3.0F;
            this.vo = random.nextFloat() * 3.0F;

            //BreakingItemParticle Constructor that takes speed
            this.xd *= 0.1;
            this.yd *= 0.1;
            this.zd *= 0.1;
            this.xd += (random.nextFloat() - 0.5D) * 0.075;
            this.yd += Math.random() * 0.1D + 0.05D;
            this.zd += (random.nextFloat() - 0.5D) * 0.075;
        }

        public boolean tick() {
            this.xo = this.x;
            this.yo = this.y;
            this.zo = this.z;
            if (this.age++ >= this.lifetime || this.y < -0.25) {
                return true;
            }
            this.yd -= 0.04D * this.gravity;
            if (this.xd != 0.0D || this.yd != 0.0D || this.zd != 0.0D) {
                bb = bb.move(this.xd, this.yd, this.zd);
                this.x = (bb.minX + bb.maxX) / 2.0D;
                this.y = bb.minY;
                this.z = (bb.minZ + bb.maxZ) / 2.0D;
            }
            this.xd *= 0.98;
            this.yd *= 0.98;
            this.zd *= 0.98;
            return false;
        }

        public ParticleRenderState snapshot(float partialTicks) {
            float x = (float) Mth.lerp(partialTicks, this.xo, this.x);
            float y = (float) Mth.lerp(partialTicks, this.yo, this.y);
            float z = (float) Mth.lerp(partialTicks, this.zo, this.z);
            return new ParticleRenderState(this.sprite.atlasLocation(), x, y, z, this.quadSize, this.getU0(), this.getU1(), this.getV0(), this.getV1());
        }

        protected float getU0() {
            return this.sprite.getU((this.uo + 1.0F) / 4.0F);
        }

        protected float getU1() {
            return this.sprite.getU(this.uo / 4.0F);
        }

        protected float getV0() {
            return this.sprite.getV(this.vo / 4.0F);
        }

        protected float getV1() {
            return this.sprite.getV((this.vo + 1.0F) / 4.0F);
        }

        protected void setSize(float particleWidth, float particleHeight) {
            if (particleWidth != this.bbWidth || particleHeight != this.bbHeight) {
                this.bbWidth = particleWidth;
                this.bbHeight = particleHeight;
                double d0 = (bb.minX + bb.maxX - particleWidth) / 2.0D;
                double d1 = (bb.minZ + bb.maxZ - particleWidth) / 2.0D;
                bb = new AABB(d0, bb.minY, d1, d0 + this.bbWidth, bb.minY + this.bbHeight, d1 + this.bbWidth);
            }
        }
    }
}