package mekanism.client.gui.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import mekanism.client.render.lib.effect.BoltRenderer.BoltGuiQuads;
import mekanism.common.lib.Color;
import mekanism.common.lib.effect.BoltEffect;
import mekanism.common.lib.effect.BoltEffect.BoltQuads;
import mekanism.common.lib.effect.BoltEffect.BoltRenderInfo;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3x2f;
import org.joml.Quaternionf;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class GuiRenderStatesTest {

    @Test
    void testTorusVerticesWindingAndScissor() {
        Matrix3x2f pose = new Matrix3x2f().translate(200, 150);
        ScreenRectangle scissor = new ScreenRectangle(150, 100, 100, 100);
        TorusGuiRenderState state = new TorusGuiRenderState(pose, 0F, 90F, 40F, 100F, 0x804C4C4C, scissor);

        Assertions.assertEquals(scissor, state.bounds());

        RecordingVertexConsumer consumer = new RecordingVertexConsumer();
        state.buildVertices(consumer);
        List<RecordedVertex> vertices = consumer.vertices;
        Assertions.assertFalse(vertices.isEmpty());
        Assertions.assertEquals(0, vertices.size() % 4, "Torus must emit complete quads");

        for (int i = 0; i < vertices.size(); i += 4) {
            RecordedVertex v0 = vertices.get(i);
            RecordedVertex v1 = vertices.get(i + 1);
            RecordedVertex v2 = vertices.get(i + 2);
            RecordedVertex v3 = vertices.get(i + 3);
            Assertions.assertEquals(0x804C4C4C, v0.color);
            Assertions.assertEquals(0x804C4C4C, v1.color);
            Assertions.assertEquals(0x804C4C4C, v2.color);
            Assertions.assertEquals(0x804C4C4C, v3.color);

            // Check 2D cross product matches ColoredRectangleRenderState CCW winding (negative in Y-down screen space)
            float cross = (v1.x - v0.x) * (v2.y - v0.y) - (v1.y - v0.y) * (v2.x - v0.x);
            Assertions.assertTrue(cross < 0F, "Expected negative 2D cross product for front-facing quad, got " + cross);
        }

        // Completely clipped outside scissor
        TorusGuiRenderState clipped = new TorusGuiRenderState(pose, 0F, 360F, 40F, 100F, 0xFFFFFFFF, new ScreenRectangle(0, 0, 10, 10));
        Assertions.assertNull(clipped.bounds());
    }

    @Test
    void testGradientRectangleFourCorners() {
        Matrix3x2f pose = new Matrix3x2f().translate(10, 20);
        int tl = 0xFFFF0000;
        int tr = 0xFF00FF00;
        int bl = 0xFF0000FF;
        int br = 0xFFFFFFFF;
        GradientRectangleRenderState state = new GradientRectangleRenderState(pose, 5, 6, 15, 26, tl, tr, bl, br, null);

        Assertions.assertEquals(new ScreenRectangle(15, 26, 10, 20), state.bounds());

        RecordingVertexConsumer consumer = new RecordingVertexConsumer();
        state.buildVertices(consumer);
        Assertions.assertEquals(4, consumer.vertices.size());

        assertVertex(consumer.vertices.get(0), 15, 26, tl);
        assertVertex(consumer.vertices.get(1), 15, 46, bl);
        assertVertex(consumer.vertices.get(2), 25, 46, br);
        assertVertex(consumer.vertices.get(3), 25, 26, tr);
    }

    @Test
    void testColoredBlitVerticesAndUv() {
        Matrix3x2f pose = new Matrix3x2f().translate(5, 10);
        int tl = 0xFF112233;
        int tr = 0xFF445566;
        int bl = 0xFF778899;
        int br = 0xFFAABBCC;
        ColoredBlitRenderState state = new ColoredBlitRenderState(
              RenderPipelines.GUI_TEXTURED, TextureSetup.noTexture(), pose,
              2, 4, 22, 14,
              0.25F, 0.75F, 0.1F, 0.9F,
              tl, tr, bl, br,
              new ScreenRectangle(0, 0, 20, 20)
        );

        Assertions.assertEquals(new ScreenRectangle(7, 14, 13, 6), state.bounds());

        RecordingVertexConsumer consumer = new RecordingVertexConsumer();
        state.buildVertices(consumer);
        Assertions.assertEquals(4, consumer.vertices.size());

        assertVertexUv(consumer.vertices.get(0), 7, 14, 0.25F, 0.1F, tl);
        assertVertexUv(consumer.vertices.get(1), 7, 24, 0.25F, 0.9F, bl);
        assertVertexUv(consumer.vertices.get(2), 27, 24, 0.75F, 0.9F, br);
        assertVertexUv(consumer.vertices.get(3), 27, 14, 0.75F, 0.1F, tr);
    }

    @Test
    void testBoltGuiRenderState() {
        BoltEffect effect = new BoltEffect(new BoltRenderInfo().color(Color.rgbad(0.45F, 0.45F, 0.5F, 1)), new Vec3(47, 50, 0), new Vec3(147, 50, 0), 15)
              .count(1)
              .size(1);
        List<BoltQuads> quads = effect.generate();
        Assertions.assertFalse(quads.isEmpty());

        int expectedColor = effect.getColor().argb();
        BoltGuiQuads batch = new BoltGuiQuads(quads, 0, quads.size(), expectedColor);
        Matrix3x2f pose = new Matrix3x2f().translate(100, 50);
        ScreenRectangle scissor = new ScreenRectangle(146, 69, 102, 66);
        BoltGuiRenderState state = new BoltGuiRenderState(pose, List.of(batch), 46, 19, 148, 85, scissor);

        Assertions.assertEquals(scissor, state.bounds());
        Assertions.assertEquals(BoltGuiRenderState.GUI_LIGHTNING, state.pipeline());

        RecordingVertexConsumer consumer = new RecordingVertexConsumer();
        state.buildVertices(consumer);
        Assertions.assertFalse(consumer.vertices.isEmpty());
        Assertions.assertEquals(0, consumer.vertices.size() % 4, "Bolt quads must emit multiples of 4 vertices");
        for (RecordedVertex v : consumer.vertices) {
            Assertions.assertEquals(expectedColor, v.color);
        }
    }

    @Test
    void testRobitSkinGuiRenderStateBoundsAndScissor() {
        Matrix3x2f pose = new Matrix3x2f().translate(50, 30);
        ScreenRectangle scissor = new ScreenRectangle(60, 40, 40, 40);
        RobitSkinGuiRenderState state = new RobitSkinGuiRenderState(null, new Quaternionf(), pose, 10, 10, 58, 58, 48F, scissor);

        Assertions.assertEquals(new ScreenRectangle(60, 40, 40, 40), state.bounds());
        Assertions.assertEquals(pose, state.pose());
    }

    private static void assertVertex(RecordedVertex v, float x, float y, int color) {
        Assertions.assertEquals(x, v.x, 1e-4F);
        Assertions.assertEquals(y, v.y, 1e-4F);
        Assertions.assertEquals(color, v.color);
    }

    private static void assertVertexUv(RecordedVertex v, float x, float y, float u, float vCoord, int color) {
        assertVertex(v, x, y, color);
        Assertions.assertEquals(u, v.u, 1e-4F);
        Assertions.assertEquals(vCoord, v.v, 1e-4F);
    }

    private static class RecordedVertex {
        final float x;
        final float y;
        float u;
        float v;
        int color;

        RecordedVertex(float x, float y) {
            this.x = x;
            this.y = y;
        }
    }

    private static class RecordingVertexConsumer implements VertexConsumer {
        final List<RecordedVertex> vertices = new ArrayList<>();
        private RecordedVertex current;

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            current = new RecordedVertex(x, y);
            vertices.add(current);
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            current.color = (alpha << 24) | (red << 16) | (green << 8) | blue;
            return this;
        }

        @Override
        public VertexConsumer setColor(int color) {
            current.color = color;
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            current.u = u;
            current.v = v;
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setNormal(float normalX, float normalY, float normalZ) {
            return this;
        }

        @Override
        public VertexConsumer setLineWidth(float width) {
            return this;
        }
    }
}
