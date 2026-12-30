package mekanism.client.render.armor;

import mekanism.client.render.armor.MekaSuitArmor.ModelPos;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.BakedQuad.MaterialInfo;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.client.model.quad.BakedColors;
import net.neoforged.neoforge.client.model.quad.BakedNormals;
import org.joml.Vector3f;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class MekaSuitArmorTest {

    private static BakedQuad createQuad(Vector3f p0, Vector3f p1, Vector3f p2, Vector3f p3, Direction dir, int lightEmission, BakedNormals normals) {
        MaterialInfo mat = new MaterialInfo(null, ChunkSectionLayer.SOLID, null, -1, true, lightEmission, true);
        return new BakedQuad(p0, p1, p2, p3, 0L, 1L, 2L, 3L, dir, mat, normals, BakedColors.DEFAULT);
    }

    @Test
    @DisplayName("ModelPos.get matches body, limb, and wing component names case-insensitively")
    void testModelPosLookup() {
        Assertions.assertEquals(ModelPos.HEAD, ModelPos.get("helmet_head_armor"));
        Assertions.assertEquals(ModelPos.BODY, ModelPos.get("CHEST_BODY_CORE"));
        Assertions.assertEquals(ModelPos.LEFT_ARM, ModelPos.get("chest_left_arm_plate"));
        Assertions.assertEquals(ModelPos.RIGHT_ARM, ModelPos.get("chest_right_arm_plate"));
        Assertions.assertEquals(ModelPos.LEFT_LEG, ModelPos.get("pants_left_leg_guard"));
        Assertions.assertEquals(ModelPos.RIGHT_LEG, ModelPos.get("boots_right_leg_sole"));
        Assertions.assertEquals(ModelPos.LEFT_WING, ModelPos.get("elytra_left_wing"));
        Assertions.assertEquals(ModelPos.RIGHT_WING, ModelPos.get("elytra_right_wing"));
        Assertions.assertNull(ModelPos.get("unknown_component"));
    }

    @Test
    @DisplayName("ModelPos.transformQuad applies 180-degree Z rotation and part offset to vertices")
    void testTransformQuadPositions() {
        BakedQuad input = createQuad(
              new Vector3f(0.25F, 0.5F, 0.75F),
              new Vector3f(1.0F, 0.0F, -0.5F),
              new Vector3f(-0.5F, 1.5F, 0.0F),
              new Vector3f(0.0F, 1.0F, 1.0F),
              Direction.NORTH,
              0,
              BakedNormals.UNSPECIFIED
        );

        BakedQuad bodyQuad = ModelPos.BODY.transformQuad(input, false);
        Assertions.assertEquals(new Vector3f(-0.25F, 1.0F, 0.75F), bodyQuad.position0());
        Assertions.assertEquals(new Vector3f(-1.0F, 1.5F, -0.5F), bodyQuad.position1());
        Assertions.assertEquals(new Vector3f(0.5F, 0.0F, 0.0F), bodyQuad.position2());
        Assertions.assertEquals(new Vector3f(0.0F, 0.5F, 1.0F), bodyQuad.position3());

        // LEFT_ARM offset is (-0.3125, -0.125, 0)
        BakedQuad leftArmQuad = ModelPos.LEFT_ARM.transformQuad(input, false);
        Assertions.assertEquals(new Vector3f(-0.5625F, 0.875F, 0.75F), leftArmQuad.position0());
        // RIGHT_ARM offset is (0.3125, -0.125, 0)
        BakedQuad rightArmQuad = ModelPos.RIGHT_ARM.transformQuad(input, false);
        Assertions.assertEquals(new Vector3f(0.0625F, 0.875F, 0.75F), rightArmQuad.position0());
    }

    @Test
    @DisplayName("ModelPos.transformQuad rotates face directions and packed normals by 180 degrees around Z")
    void testTransformQuadDirectionAndNormals() {
        int packedNormal = BakedNormals.pack(0.6F, -0.8F, 0.0F);
        BakedQuad input = createQuad(
              new Vector3f(0, 0, 0),
              new Vector3f(1, 0, 0),
              new Vector3f(1, 1, 0),
              new Vector3f(0, 1, 0),
              Direction.UP,
              0,
              BakedNormals.of(packedNormal)
        );

        BakedQuad transformed = ModelPos.HEAD.transformQuad(input, false);
        Assertions.assertEquals(Direction.DOWN, transformed.direction());
        int rotatedNormal = transformed.bakedNormals().normal(0);
        Assertions.assertEquals(-BakedNormals.unpackX(packedNormal), BakedNormals.unpackX(rotatedNormal), 0.02F);
        Assertions.assertEquals(-BakedNormals.unpackY(packedNormal), BakedNormals.unpackY(rotatedNormal), 0.02F);
        Assertions.assertEquals(BakedNormals.unpackZ(packedNormal), BakedNormals.unpackZ(rotatedNormal), 0.02F);

        Assertions.assertEquals(Direction.WEST, ModelPos.BODY.transformQuad(
              createQuad(new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f(), Direction.EAST, 0, BakedNormals.UNSPECIFIED), false).direction());
        Assertions.assertEquals(Direction.NORTH, ModelPos.BODY.transformQuad(
              createQuad(new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f(), Direction.NORTH, 0, BakedNormals.UNSPECIFIED), false).direction());
    }

    @Test
    @DisplayName("ModelPos.transformQuad sets lightEmission to 15 for fullbright LED quads")
    void testTransformQuadFullbright() {
        BakedQuad input = createQuad(
              new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f(),
              Direction.SOUTH, 0, BakedNormals.UNSPECIFIED
        );

        BakedQuad regular = ModelPos.BODY.transformQuad(input, false);
        Assertions.assertEquals(0, regular.materialInfo().lightEmission());

        BakedQuad led = ModelPos.BODY.transformQuad(input, true);
        Assertions.assertEquals(15, led.materialInfo().lightEmission());
    }
}
