package mekanism.common.registries;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import mekanism.common.Mekanism;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class HDPEElytraAssetTest {

    @Test
    @DisplayName("HDPE_ELYTRA equipment asset key and JSON/texture resources are properly defined")
    void testHdpeElytraEquipmentAssetResources() throws IOException {
        Assertions.assertEquals(Mekanism.rl("hdpe_elytra"), MekanismEquipmentAssets.HDPE_ELYTRA.identifier());

        ClassLoader cl = getClass().getClassLoader();
        try (InputStream jsonStream = cl.getResourceAsStream("assets/mekanism/equipment/hdpe_elytra.json")) {
            Assertions.assertNotNull(jsonStream, "Missing assets/mekanism/equipment/hdpe_elytra.json");
            JsonObject root = JsonParser.parseReader(new InputStreamReader(jsonStream, StandardCharsets.UTF_8)).getAsJsonObject();
            JsonObject layers = root.getAsJsonObject("layers");
            Assertions.assertNotNull(layers, "Missing layers object in hdpe_elytra.json");
            JsonArray wings = layers.getAsJsonArray("wings");
            Assertions.assertNotNull(wings, "Missing wings array in hdpe_elytra.json");
            Assertions.assertEquals(1, wings.size());
            Assertions.assertEquals("mekanism:hdpe_elytra", wings.get(0).getAsJsonObject().get("texture").getAsString());
        }

        try (InputStream textureStream = cl.getResourceAsStream("assets/mekanism/textures/entity/equipment/wings/hdpe_elytra.png")) {
            Assertions.assertNotNull(textureStream, "Missing assets/mekanism/textures/entity/equipment/wings/hdpe_elytra.png");
            Assertions.assertTrue(textureStream.readAllBytes().length > 0);
        }
    }

    @Test
    @DisplayName("MekaSuit shader files are updated for MC 26.1.2 RenderPipeline without legacy JSON")
    void testMekaSuitShaderResources() throws IOException {
        ClassLoader cl = getClass().getClassLoader();
        try (InputStream vsh = cl.getResourceAsStream("assets/mekanism/shaders/core/rendertype_mekasuit.vsh")) {
            Assertions.assertNotNull(vsh, "Missing rendertype_mekasuit.vsh");
            String source = new String(vsh.readAllBytes(), StandardCharsets.UTF_8);
            Assertions.assertTrue(source.contains("#version 330"));
            Assertions.assertTrue(source.contains("#moj_import <minecraft:dynamictransforms.glsl>"));
            Assertions.assertTrue(source.contains("sample_lightmap(Sampler2, UV2)"));
        }

        try (InputStream fsh = cl.getResourceAsStream("assets/mekanism/shaders/core/rendertype_mekasuit.fsh")) {
            Assertions.assertNotNull(fsh, "Missing rendertype_mekasuit.fsh");
            String source = new String(fsh.readAllBytes(), StandardCharsets.UTF_8);
            Assertions.assertTrue(source.contains("#version 330"));
            Assertions.assertTrue(source.contains("shouldTint"));
            Assertions.assertTrue(source.contains("apply_fog("));
        }

        Assertions.assertNull(cl.getResourceAsStream("assets/mekanism/shaders/core/rendertype_mekasuit.json"),
              "Legacy rendertype_mekasuit.json should be removed");
    }
}
