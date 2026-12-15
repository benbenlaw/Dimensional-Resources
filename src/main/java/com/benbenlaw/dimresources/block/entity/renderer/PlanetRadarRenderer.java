package com.benbenlaw.dimresources.block.entity.renderer;

import com.benbenlaw.dimresources.DimResources;
import com.benbenlaw.dimresources.block.entity.PlanetRadarBlockEntity;
import com.benbenlaw.dimresources.loader.SkyObjectData;
import com.benbenlaw.dimresources.loader.SkyObjectLoader;
import com.benbenlaw.dimresources.util.SkyObjectMath;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class PlanetRadarRenderer implements BlockEntityRenderer<PlanetRadarBlockEntity, PlanetRadarRenderState> {

    private static final int LOOP_TICKS = 72000;
    private static final int FULL_BRIGHT = 0xF000F0;

    private static final float CENTER_HEIGHT = 1.25f;
    private static final float HOME_SIZE = 0.36f;
    private static final float FIRST_ORBIT = 0.4f;
    private static final float LAST_ORBIT = 0.75f;
    private static final int PATH_SEGMENTS = 128;
    private static final float PATH_WIDTH = 0.005f;
    private static final int MARKER_COLOR = 0xFFFF2020;

    private static final float PLANET_UV_MIN = 11f / 32f;
    private static final float PLANET_UV_MAX = 21f / 32f;

    private static final Identifier WHITE_TEXTURE = Identifier.withDefaultNamespace("textures/block/white_concrete.png");

    //Renderers are rebuilt on resource reload, so this picks up new images with F3+T
    private final Map<ResourceKey<Level>, Identifier> homeTextures = new HashMap<>();

    public PlanetRadarRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public PlanetRadarRenderState createRenderState() {
        return new PlanetRadarRenderState();
    }

    @Override
    public void extractRenderState(PlanetRadarBlockEntity blockEntity, PlanetRadarRenderState state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(blockEntity, state, partialTicks, cameraPosition, breakProgress);

        state.orbits.clear();

        Level level = blockEntity.getLevel();
        if (level == null) return;

        Identifier dimension = level.dimension().identifier();
        state.homeTexture = homeTextures.computeIfAbsent(level.dimension(), PlanetRadarRenderer::findHomeTexture);
        state.time = level.getGameTime() % LOOP_TICKS + partialTicks;

        float gameTime = level.getGameTime() + partialTicks;

        List<Map.Entry<Identifier, SkyObjectData>> planets = SkyObjectLoader.SKY_OBJECTS.entrySet().stream()
                .filter(entry -> entry.getValue().isValidIn(dimension))
                .sorted(Comparator.<Map.Entry<Identifier, SkyObjectData>>comparingDouble(entry -> entry.getValue().distance())
                        .thenComparing(entry -> entry.getKey().toString()))
                .toList();

        float spacing = planets.size() > 1 ? (LAST_ORBIT - FIRST_ORBIT) / (planets.size() - 1) : 0f;

        for (int i = 0; i < planets.size(); i++) {
            SkyObjectData sky = planets.get(i).getValue();
            float radius = FIRST_ORBIT + spacing * i;
            Identifier texture = sky.texture().withPath(path -> "textures/environment/celestial/" + path + ".png");
            float size = Math.clamp(sky.size() / 100f, 0.07f, 0.18f);

            state.orbits.add(new PlanetRadarRenderState.Orbit(texture, sky.beamColor(), size,
                    position(sky, gameTime, radius), path(sky, gameTime, radius)));
        }
    }

    private static Vector3f position(SkyObjectData sky, float gameTime, float radius) {
        Vec3 direction = SkyObjectMath.direction(sky, gameTime);
        return direction.scale(radius).toVector3f();
    }

    private static List<Vector3f> path(SkyObjectData sky, float gameTime, float radius) {
        float speed = Math.abs(sky.speedZ() != 0f ? sky.speedZ() : sky.speedX());
        if (speed == 0f) return List.of();

        float period = 360f / speed;
        List<Vector3f> points = new ArrayList<>(PATH_SEGMENTS + 1);

        for (int i = 0; i <= PATH_SEGMENTS; i++) {
            float offset = period * ((float) i / PATH_SEGMENTS - 0.5f);
            points.add(position(sky, gameTime + offset, radius));
        }
        return points;
    }

    //Uses textures/environment/radar/<namespace>/<path>.png of the dimension id if there is one,
    //so a modpack can add an image for any dimension with a resource pack
    private static Identifier findHomeTexture(ResourceKey<Level> dimension) {
        Identifier id = dimension.identifier();
        Identifier custom = DimResources.identifier("textures/environment/radar/" + id.getNamespace() + "/" + id.getPath() + ".png");
        if (Minecraft.getInstance().getResourceManager().getResource(custom).isPresent()) return custom;

        if (dimension == Level.NETHER) return Identifier.withDefaultNamespace("textures/block/netherrack.png");
        if (dimension == Level.END) return Identifier.withDefaultNamespace("textures/block/end_stone.png");
        return DimResources.identifier("textures/block/dimensional_stone.png");
    }

    @Override
    public void submit(PlanetRadarRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.homeTexture == null) return;

        poseStack.pushPose();
        poseStack.translate(0.5f, CENTER_HEIGHT, 0.5f);

        submitCube(poseStack, collector, state.homeTexture, HOME_SIZE, 0f, 1f);
        submitMarker(poseStack, collector);

        for (int i = 0; i < state.orbits.size(); i++) {
            PlanetRadarRenderState.Orbit orbit = state.orbits.get(i);

            submitPath(poseStack, collector, orbit.path(), orbit.color());

            poseStack.pushPose();
            poseStack.translate(orbit.position().x, orbit.position().y, orbit.position().z);
            poseStack.mulPose(Axis.YP.rotationDegrees(spin(state.time, 360)));
            submitCube(poseStack, collector, orbit.texture(), orbit.size(), PLANET_UV_MIN, PLANET_UV_MAX);
            poseStack.popPose();
        }

        poseStack.popPose();
    }

    private static void submitMarker(PoseStack poseStack, SubmitNodeCollector collector) {
        float y = HOME_SIZE / 2f + 0.002f;
        float arm = HOME_SIZE * 0.34f;
        float width = HOME_SIZE * 0.05f;

        for (int angle = 45; angle < 180; angle += 90) {
            poseStack.pushPose();
            poseStack.translate(0f, y + angle * 0.000005f, 0f);
            poseStack.mulPose(Axis.YP.rotationDegrees(angle));

            collector.submitCustomGeometry(poseStack, RenderTypes.entitySolid(WHITE_TEXTURE), (pose, consumer) -> {
                addVertex(consumer, pose, -arm, 0f, -width, MARKER_COLOR, 0f, 0f, 0f, 1f, 0f);
                addVertex(consumer, pose, -arm, 0f, width, MARKER_COLOR, 0f, 1f, 0f, 1f, 0f);
                addVertex(consumer, pose, arm, 0f, width, MARKER_COLOR, 1f, 1f, 0f, 1f, 0f);
                addVertex(consumer, pose, arm, 0f, -width, MARKER_COLOR, 1f, 0f, 0f, 1f, 0f);
            });
            poseStack.popPose();
        }
    }

    private static float spin(float time, int turnsPerLoop) {
        return (time * turnsPerLoop / LOOP_TICKS) % 1f * 360f;
    }

    private static void submitCube(PoseStack poseStack, SubmitNodeCollector collector, Identifier texture, float size, float uvMin, float uvMax) {
        float h = size / 2f;

        collector.submitCustomGeometry(poseStack, RenderTypes.entitySolid(texture), (pose, consumer) -> {
            for (Direction face : Direction.values()) {
                float nx = face.getStepX(), ny = face.getStepY(), nz = face.getStepZ();

                float ax = ny != 0 ? 1 : nz, ay = 0, az = ny != 0 ? 0 : -nx;
                float bx = ny * az - nz * ay, by = nz * ax - nx * az, bz = nx * ay - ny * ax;

                float[][] corners = {{-1, -1, uvMin, uvMax}, {1, -1, uvMax, uvMax}, {1, 1, uvMax, uvMin}, {-1, 1, uvMin, uvMin}};

                for (float[] c : corners) {
                    addVertex(consumer, pose,
                            (nx + ax * c[0] + bx * c[1]) * h,
                            (ny + ay * c[0] + by * c[1]) * h,
                            (nz + az * c[0] + bz * c[1]) * h,
                            0xFFFFFFFF, c[2], c[3], nx, ny, nz);
                }
            }
        });
    }

    private static void submitPath(PoseStack poseStack, SubmitNodeCollector collector, List<Vector3f> path, int color) {
        if (path.size() < 2) return;

        collector.submitCustomGeometry(poseStack, RenderTypes.energySwirl(WHITE_TEXTURE, 0f, 0f), (pose, consumer) -> {
            int segments = path.size() - 1;

            for (int i = 0; i < segments; i++) {
                Vector3f from = path.get(i);
                Vector3f to = path.get(i + 1);

                int fromColor = fade(color, (float) i / segments);
                int toColor = fade(color, (float) (i + 1) / segments);

                Vector3f outward = new Vector3f(from).normalize();
                Vector3f side = new Vector3f(to).sub(from).cross(outward);
                if (side.lengthSquared() < 1.0e-10f) continue;

                for (Vector3f offset : List.of(side.normalize(PATH_WIDTH), outward.mul(PATH_WIDTH))) {
                    addVertex(consumer, pose, from.x - offset.x, from.y - offset.y, from.z - offset.z, fromColor, 0f, 0f, 0f, 1f, 0f);
                    addVertex(consumer, pose, to.x - offset.x, to.y - offset.y, to.z - offset.z, toColor, 1f, 0f, 0f, 1f, 0f);
                    addVertex(consumer, pose, to.x + offset.x, to.y + offset.y, to.z + offset.z, toColor, 1f, 1f, 0f, 1f, 0f);
                    addVertex(consumer, pose, from.x + offset.x, from.y + offset.y, from.z + offset.z, fromColor, 0f, 1f, 0f, 1f, 0f);
                }
            }
        });
    }

    private static int fade(int color, float along) {
        float strength = 1f - Math.abs(along - 0.5f) * 1.7f;
        int r = (int) (((color >> 16) & 255) * strength);
        int g = (int) (((color >> 8) & 255) * strength);
        int b = (int) ((color & 255) * strength);
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    private static void addVertex(VertexConsumer consumer, PoseStack.Pose pose, float x, float y, float z, int color, float u, float v, float nx, float ny, float nz) {
        consumer.addVertex(pose, x, y, z)
                .setColor(color)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(FULL_BRIGHT)
                .setNormal(pose, nx, ny, nz);
    }

    @Override
    public @NonNull AABB getRenderBoundingBox(PlanetRadarBlockEntity blockEntity) {
        return new AABB(blockEntity.getBlockPos()).inflate(1.0, 0.0, 1.0).expandTowards(0.0, 1.5, 0.0);
    }
}
