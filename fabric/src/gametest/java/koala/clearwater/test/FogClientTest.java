package koala.clearwater.test;

import koala.clearwater.ClearWaterConfig.LavaConfig;
import koala.clearwater.ClearWaterConfig.PowderedSnowConfig;
import koala.clearwater.ClearWaterConfig.WaterConfig;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.world.level.material.FogType;

public class FogClientTest implements FabricClientGameTest {
    // Large enough that the biome blend around the player only samples the biome under test.
    private static final String BIOME_AREA = "-16 60 -16 16 84 16";

    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
            TestServerContext server = singleplayer.getServer();
            server.runCommand("gamemode creative @p");
            server.runCommand("time set noon");
            server.runCommand("weather clear");
            server.runCommand("forceload add -16 -16 80 32");
            server.runCommand("tp @p 0 80 0");
            server.waitFor(s -> s.overworld().hasChunk(-1, -1) && s.overworld().hasChunk(5, 2));
            buildPool(server, 0, "water");
            buildPool(server, 32, "lava");
            buildPool(server, 64, "powder_snow");

            testWater(context, singleplayer);
            testLava(context, server);
            testPowderedSnow(context, server);
        }
    }

    private static void testWater(ClientGameTestContext context, TestSingleplayerContext singleplayer) {
        TestServerContext server = singleplayer.getServer();
        server.runCommand("fillbiome " + BIOME_AREA + " minecraft:plains");
        enterPool(context, server, 0, FogType.WATER);
        singleplayer.getConnection().waitForChunksRender();

        context.runOnClient(client -> WaterConfig.fadeInWater = false);
        checkFog(context, "water defaults", -8, 250);
        context.takeScreenshot("water-clear");

        context.runOnClient(client -> {
            WaterConfig.fogNearPlaneWater = 4;
            WaterConfig.fogFarPlaneWater = 180;
        });
        checkFog(context, "water custom distances", 4, 180);

        context.runOnClient(client -> {
            WaterConfig.fogNearPlaneWater = -8;
            WaterConfig.fogFarPlaneWater = 250;
            WaterConfig.fadeInWater = true;
        });
        checkFadedFog(context, "water fade in", -8, 250);

        context.runOnClient(client -> WaterConfig.enableWater = false);
        checkFadedFog(context, "water disabled", -8, 96);
        context.takeScreenshot("water-vanilla");

        context.runOnClient(client -> {
            WaterConfig.enableWater = true;
            WaterConfig.fadeInWater = false;
        });

        // Swamps multiply the end distance by 0.85.
        server.runCommand("fillbiome " + BIOME_AREA + " minecraft:swamp");
        context.waitTicks(20);
        checkFog(context, "swamp scaled", -8, 212.5f);
        context.takeScreenshot("water-swamp");

        context.runOnClient(client -> WaterConfig.scaleWithBiomeFog = false);
        checkFog(context, "swamp unscaled", -8, 250);
        context.runOnClient(client -> WaterConfig.scaleWithBiomeFog = true);

        // This biome sets the start distance to 4 and the end distance to 48, half of vanilla's 96.
        server.runCommand("fillbiome " + BIOME_AREA + " clearwater-test:murky");
        context.waitTicks(20);
        checkFog(context, "custom biome scaled", 4, 125);

        context.runOnClient(client -> WaterConfig.fadeInWater = true);
    }

    private static void testLava(ClientGameTestContext context, TestServerContext server) {
        server.runCommand("effect give @p minecraft:fire_resistance infinite");
        enterPool(context, server, 32, FogType.LAVA);
        checkFog(context, "lava defaults", 0, 10);
        context.takeScreenshot("lava-clear");

        context.runOnClient(client -> LavaConfig.enableLava = false);
        checkFog(context, "lava disabled", 0, 5);
        context.runOnClient(client -> LavaConfig.enableLava = true);
    }

    private static void testPowderedSnow(ClientGameTestContext context, TestServerContext server) {
        enterPool(context, server, 64, FogType.POWDER_SNOW);
        checkFog(context, "powdered snow defaults", 0, 6);
        context.takeScreenshot("snow-clear");

        context.runOnClient(client -> PowderedSnowConfig.enablePowderedSnow = false);
        checkFog(context, "powdered snow disabled", 0, 2);
        context.runOnClient(client -> PowderedSnowConfig.enablePowderedSnow = true);
    }

    private static void buildPool(TestServerContext server, int x, String block) {
        String from = (x - 8) + " 71 -8 ";
        server.runCommand("fill " + (x - 8) + " 70 -8 " + (x + 8) + " 70 32 minecraft:sea_lantern");
        server.runCommand("fill " + from + (x + 8) + " 78 32 minecraft:" + block);
        for (int z = 4; z <= 28; z += 8) {
            server.runCommand("fill " + (x - 2) + " 71 " + z + " " + (x - 2) + " 75 " + z + " minecraft:gold_block");
            server.runCommand("fill " + (x + 2) + " 71 " + z + " " + (x + 2) + " 75 " + z + " minecraft:gold_block");
        }
    }

    private static void enterPool(ClientGameTestContext context, TestServerContext server, int x, FogType fogType) {
        server.runCommand("tp @p " + x + " 71 0 0 0");
        context.waitFor(client -> client.gameRenderer.mainCamera().getFogType() == fogType);
        context.waitTicks(5);
    }

    private static void checkFog(ClientGameTestContext context, String name, float start, float end) {
        context.waitTicks(3);
        context.runOnClient(client -> checkFogData(client, name, start, end));
    }

    // Water vision rises every tick, so it has to be read together with the fog.
    private static void checkFadedFog(ClientGameTestContext context, String name, float start, float end) {
        context.waitTicks(3);
        context.runOnClient(client -> checkFogData(client, name, start, end * Math.max(0.25f, client.player.getWaterVision())));
    }

    private static void checkFogData(Minecraft client, String name, float start, float end) {
        FogData fog = client.gameRenderer.gameRenderState().levelRenderState.cameraRenderState.fogData;
        checkDistance(name + " start", start, fog.environmentalStart);
        checkDistance(name + " end", end, fog.environmentalEnd);
        checkDistance(name + " sky end", end, fog.skyEnd);
        checkDistance(name + " cloud end", end, fog.cloudEnd);
    }

    private static void checkDistance(String name, float expected, float actual) {
        if (!(Math.abs(actual - expected) <= 0.1f)) {
            throw new AssertionError(name + ": expected " + expected + ", got " + actual);
        }
    }
}
