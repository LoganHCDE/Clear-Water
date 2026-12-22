package koala.clearwater;

import com.teamresourceful.resourcefulconfig.api.client.ResourcefulConfigScreen;
import com.teamresourceful.resourcefulconfig.api.loader.Configurator;
import net.minecraft.client.Camera;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.world.attribute.EnvironmentAttributes;

public class ClearWater {
    public static final String MOD_ID = "clearwater";
    public static final Configurator CONFIGURATOR = new Configurator(MOD_ID);

    public static void init() {
        CONFIGURATOR.register(ClearWaterConfig.class);
    }

    public static Screen configScreen(Screen parent) {
        return ResourcefulConfigScreen.make(CONFIGURATOR, ClearWaterConfig.class).withParent(parent).build();
    }

    public static void handleFog(Camera camera, float partialTicks, FogData fog) {
        switch (camera.getFogType()) {
            case WATER -> {
                if (ClearWaterConfig.WaterConfig.enableWater) {
                    float nearPlane = ClearWaterConfig.WaterConfig.fogNearPlaneWater;
                    float farPlane = ClearWaterConfig.WaterConfig.fogFarPlaneWater;
                    if (ClearWaterConfig.WaterConfig.scaleWithBiomeFog) {
                        // The probe returns vanilla's distances after biome modifiers, blended across biome borders.
                        float biomeStart = camera.attributeProbe().getValue(EnvironmentAttributes.WATER_FOG_START_DISTANCE, partialTicks);
                        float biomeEnd = camera.attributeProbe().getValue(EnvironmentAttributes.WATER_FOG_END_DISTANCE, partialTicks);
                        // The default start is negative, so a ratio could flip its sign. Shift it instead.
                        nearPlane += biomeStart - EnvironmentAttributes.WATER_FOG_START_DISTANCE.defaultValue();
                        farPlane *= biomeEnd / EnvironmentAttributes.WATER_FOG_END_DISTANCE.defaultValue();
                    }
                    if (camera.entity() instanceof LocalPlayer player && ClearWaterConfig.WaterConfig.fadeInWater) {
                        farPlane *= Math.max(0.25f, player.getWaterVision());
                    }
                    setFog(fog, nearPlane, Math.max(nearPlane, farPlane));
                }
            }
            case LAVA -> {
                if (ClearWaterConfig.LavaConfig.enableLava) {
                    setFog(fog, ClearWaterConfig.LavaConfig.fogNearPlaneLava, ClearWaterConfig.LavaConfig.fogFarPlaneLava);
                }
            }
            case POWDER_SNOW -> {
                if (ClearWaterConfig.PowderedSnowConfig.enablePowderedSnow) {
                    setFog(fog, ClearWaterConfig.PowderedSnowConfig.fogNearPlaneSnow, ClearWaterConfig.PowderedSnowConfig.fogFarPlaneSnow);
                }
            }
            default -> {
            }
        }
    }

    private static void setFog(FogData fog, float nearPlane, float farPlane) {
        fog.environmentalStart = nearPlane;
        fog.environmentalEnd = farPlane;
        fog.skyEnd = farPlane;
        fog.cloudEnd = farPlane;
    }
}
