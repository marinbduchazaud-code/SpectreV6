package dev.spectre;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.function.Predicate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.OptionalInt;

/**
 * Block ESP for 1.21.11. Rendering follows the Fabric docs' "Rendering in the World"
 * custom render pipeline pattern: a copy of DEBUG_FILLED_BOX with the depth test disabled.
 */
public final class BlockEsp {
    private record Target(BlockPos pos, int rgb) {}

    private static final int MAX_TARGETS = 1500;
    private static final int SCAN_INTERVAL_TICKS = 20;
    private static final float EDGE = 0.03f;

    private static final RenderPipeline PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath(SpectreClient.MOD_ID, "pipeline/esp_through_walls"))
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .build());

    private static final ByteBufferBuilder ALLOCATOR = new ByteBufferBuilder(RenderType.SMALL_BUFFER_SIZE);
    private static final Vector4f COLOR_MODULATOR = new Vector4f(1f, 1f, 1f, 1f);
    private static final Vector3f MODEL_OFFSET = new Vector3f();
    private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();

    private static int boxCount;
    private static BufferBuilder buffer;
    private static MappableRingBuffer vertexBuffer;

    private static boolean enabled;
    private static boolean entityEsp;
    private static boolean tracers;
    private static boolean waypoints;
    private static boolean chunkBorders;
    private static volatile List<Target> targets = List.of();
    private static Map<Block, Integer> wanted = Map.of();
    private static int builtVersion = -1;
    private static int cooldown;

    private BlockEsp() {}

    public static boolean isEnabled() {
        return enabled;
    }

    public static void toggle(Minecraft mc) {
        set(mc, !enabled);
    }

    public static void set(Minecraft mc, boolean on) {
        if (on == enabled) return;
        if (on && !SpectreClient.allowed(mc)) return;
        enabled = on;
        cooldown = 0;
        if (!enabled) targets = List.of();
        SpectreClient.status(mc, "Block ESP: " + (enabled ? "ON" : "OFF"));
    }

    public static boolean isTracers() {
        return tracers;
    }

    public static void setTracers(Minecraft mc, boolean on) {
        if (on == tracers) return;
        if (on && !SpectreClient.allowed(mc)) return;
        tracers = on;
        SpectreClient.status(mc, "Tracers: " + (tracers ? "ON" : "OFF"));
    }

    public static boolean isChunkBorders() {
        return chunkBorders;
    }

    public static void setChunkBorders(Minecraft mc, boolean on) {
        if (on == chunkBorders) return;
        chunkBorders = on;
        SpectreClient.status(mc, "ChunkBorders: " + (on ? "ON" : "OFF"));
    }

    public static boolean isWaypoints() {
        return waypoints;
    }

    public static void setWaypoints(Minecraft mc, boolean on) {
        if (on == waypoints) return;
        waypoints = on;
        SpectreClient.status(mc, "Waypoints: " + (waypoints ? "ON" : "OFF"));
    }

    public static boolean isEntityEsp() {
        return entityEsp;
    }

    public static void setEntityEsp(Minecraft mc, boolean on) {
        if (on == entityEsp) return;
        if (on && !SpectreClient.allowed(mc)) return;
        entityEsp = on;
        SpectreClient.status(mc, "Entity ESP: " + (entityEsp ? "ON" : "OFF"));
    }

    public static void reset() {
        enabled = false;
        entityEsp = false;
        tracers = false;
        waypoints = false;
        chunkBorders = false;
        targets = List.of();
    }

    // ------------------------------------------------------------------ scanning

    private static void rebuildWanted() {
        Map<Block, Integer> map = new HashMap<>();
        for (String s : Config.blocks) {
            Identifier id = Identifier.tryParse(s);
            if (id == null) continue;
            BuiltInRegistries.BLOCK.getOptional(id).ifPresent(b -> map.put(b, colorFor(id)));
        }
        wanted = map;
        builtVersion = Config.version;
    }

    private static int colorFor(Identifier id) {
        String p = id.getPath();
        if (p.contains("diamond")) return 0x33FFFF;
        if (p.contains("emerald")) return 0x33FF33;
        if (p.contains("ancient_debris")) return 0xC07040;
        if (p.contains("gold")) return 0xFFD700;
        if (p.contains("redstone")) return 0xFF2020;
        if (p.contains("lapis")) return 0x3050FF;
        if (p.equals("spawner")) return 0xAA00FF;
        float hue = (id.toString().hashCode() & 0x7FFFFFFF) % 360 / 360f;
        return Mth.hsvToRgb(hue, 0.85f, 1f);
    }

    public static void tick(Minecraft mc) {
        if (!enabled) return;
        if (mc.player == null || mc.level == null) {
            targets = List.of();
            return;
        }
        if (builtVersion == Config.version && --cooldown > 0) return;
        cooldown = SCAN_INTERVAL_TICKS;
        if (builtVersion != Config.version) rebuildWanted();

        BlockPos origin = Freecam.isEnabled()
                ? BlockPos.containing(Freecam.x, Freecam.y, Freecam.z)
                : mc.player.blockPosition();
        targets = scan(mc.level, origin);
    }

    private static List<Target> scan(ClientLevel level, BlockPos origin) {
        if (wanted.isEmpty()) return List.of();

        int r = Config.radius;
        int minX = origin.getX() - r, maxX = origin.getX() + r;
        int minZ = origin.getZ() - r, maxZ = origin.getZ() + r;

        List<Target> out = new ArrayList<>();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        Predicate<BlockState> test = st -> wanted.containsKey(st.getBlock());

        for (int cx = minX >> 4; cx <= maxX >> 4; cx++) {
            for (int cz = minZ >> 4; cz <= maxZ >> 4; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;

                LevelChunkSection[] sections = chunk.getSections();
                for (int i = 0; i < sections.length; i++) {
                    LevelChunkSection section = sections[i];
                    if (section.hasOnlyAir() || !section.maybeHas(test)) continue;

                    int baseY = (chunk.getMinSectionY() + i) << 4;
                    for (int lx = 0; lx < 16; lx++) {
                        int x = (cx << 4) + lx;
                        if (x < minX || x > maxX) continue;
                        for (int lz = 0; lz < 16; lz++) {
                            int z = (cz << 4) + lz;
                            if (z < minZ || z > maxZ) continue;
                            for (int ly = 0; ly < 16; ly++) {
                                BlockState state = section.getBlockState(lx, ly, lz);
                                Integer color = wanted.get(state.getBlock());
                                if (color != null) {
                                    m.set(x, baseY + ly, z);
                                    out.add(new Target(m.immutable(), color));
                                }
                            }
                        }
                    }
                }
            }
        }

        if (out.size() > MAX_TARGETS) {
            out.sort(Comparator.comparingDouble(t -> t.pos().distSqr(origin)));
            out = new ArrayList<>(out.subList(0, MAX_TARGETS));
        }
        return out;
    }

    // ------------------------------------------------------------------ rendering

    public static void render(WorldRenderContext context) {
        List<Target> list = targets;
        boolean blocksOn = enabled && !list.isEmpty();
        if (!blocksOn && !entityEsp && !tracers && !waypoints && !chunkBorders) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;

        // Geometry is written relative to the camera (double precision subtraction),
        // then rotated by the pose matrix.
        PoseStack matrices = context.matrices();
        Vec3 cam = context.worldState().cameraRenderState.pos;
        Matrix4fc pose = matrices.last().pose();

        if (buffer == null) {
            buffer = new BufferBuilder(ALLOCATOR, PIPELINE.getVertexFormatMode(), PIPELINE.getVertexFormat());
        }

        float fillA = Config.fillAlpha;
        if (blocksOn) {
            for (Target t : list) {
                BlockPos p = t.pos();
                float e = 0.002f;
                float x1 = (float) (p.getX() - cam.x) - e, y1 = (float) (p.getY() - cam.y) - e, z1 = (float) (p.getZ() - cam.z) - e;
                float x2 = x1 + 1 + 2 * e, y2 = y1 + 1 + 2 * e, z2 = z1 + 1 + 2 * e;
                drawShape(pose, x1, y1, z1, x2, y2, z2, t.rgb(), fillA);
            }
        }
        if (entityEsp) addEntities(mc, pose, cam);
        if (tracers) addTracers(mc, pose, cam);
        if (waypoints) addWaypoints(mc, pose, cam);
        if (chunkBorders) addChunkBorders(pose, cam);

        draw(mc);
    }

    private static void addTracers(Minecraft mc, Matrix4fc pose, Vec3 cam) {
        float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        boolean fc = Freecam.isEnabled();
        double yaw = Math.toRadians(fc ? Freecam.yaw : mc.player.getYRot());
        double pitch = Math.toRadians(fc ? Freecam.pitch : mc.player.getXRot());
        Vec3 a = new Vec3(-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch)).scale(0.6);
        Vec3 origin = fc ? new Vec3(Freecam.x, Freecam.y, Freecam.z) : mc.player.position();

        int n = 0;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e == mc.player) continue;
            int rgb;
            if (e instanceof Player) rgb = 0xFF4040;
            else if (e instanceof Enemy) rgb = 0xFF9020;
            else continue;
            if (e.distanceToSqr(origin) > 128.0 * 128.0) continue;

            Vec3 center = e.getPosition(pt).add(0, e.getBbHeight() / 2.0, 0).subtract(cam);
            Vec3 dir = center.subtract(a);
            Vec3 side = dir.cross(a);
            if (side.lengthSqr() < 1.0E-8) continue;
            side = side.normalize().scale(0.012);

            float r = ((rgb >> 16) & 255) / 255f, g = ((rgb >> 8) & 255) / 255f, b = (rgb & 255) / 255f;
            float al = 0.9f;
            float ax1 = (float) (a.x + side.x), ay1 = (float) (a.y + side.y), az1 = (float) (a.z + side.z);
            float ax2 = (float) (a.x - side.x), ay2 = (float) (a.y - side.y), az2 = (float) (a.z - side.z);
            float bx1 = (float) (center.x + side.x), by1 = (float) (center.y + side.y), bz1 = (float) (center.z + side.z);
            float bx2 = (float) (center.x - side.x), by2 = (float) (center.y - side.y), bz2 = (float) (center.z - side.z);

            // both faces, so it is visible whatever the culling state
            buffer.addVertex(pose, ax1, ay1, az1).setColor(r, g, b, al);
            buffer.addVertex(pose, ax2, ay2, az2).setColor(r, g, b, al);
            buffer.addVertex(pose, bx2, by2, bz2).setColor(r, g, b, al);
            buffer.addVertex(pose, bx1, by1, bz1).setColor(r, g, b, al);

            buffer.addVertex(pose, bx1, by1, bz1).setColor(r, g, b, al);
            buffer.addVertex(pose, bx2, by2, bz2).setColor(r, g, b, al);
            buffer.addVertex(pose, ax2, ay2, az2).setColor(r, g, b, al);
            buffer.addVertex(pose, ax1, ay1, az1).setColor(r, g, b, al);

            boxCount++;
            if (++n >= 100) break;
        }
    }

    private static void addChunkBorders(Matrix4fc pose, Vec3 cam) {
        int x0 = (Mth.floor(cam.x) >> 4) << 4;
        int z0 = (Mth.floor(cam.z) >> 4) << 4;
        float yb = (float) (Mth.floor(cam.y) - 24 - cam.y);
        float yt = yb + 48f;
        float ring = (float) (Mth.floor(cam.y) - cam.y);
        float t = 0.05f;
        int rgb = 0x55AAFF;
        for (int dx = 0; dx <= 16; dx += 16) {
            for (int dz = 0; dz <= 16; dz += 16) {
                float x = (float) (x0 + dx - cam.x), z = (float) (z0 + dz - cam.z);
                drawShape(pose, x - t, yb, z - t, x + t, yt, z + t, rgb, 0.6f);
            }
        }
        for (int d = 0; d <= 16; d += 16) {
            float xa = (float) (x0 - cam.x), za = (float) (z0 - cam.z);
            drawShape(pose, xa, ring, (float) (za + d) - t, xa + 16f, ring + 0.1f, (float) (za + d) + t, rgb, 0.6f);
            drawShape(pose, (float) (xa + d) - t, ring, za, (float) (xa + d) + t, ring + 0.1f, za + 16f, rgb, 0.6f);
        }
    }

    private static void addWaypoints(Minecraft mc, Matrix4fc pose, Vec3 cam) {
        String dim = Waypoints.dim(mc);
        for (Waypoints.Wp wp : Waypoints.all()) {
            if (!wp.dim().equals(dim)) continue;
            float x1 = (float) (wp.x() + 0.35 - cam.x), z1 = (float) (wp.z() + 0.35 - cam.z);
            float y1 = (float) (wp.y() - cam.y);
            drawShape(pose, x1, y1, z1, x1 + 0.3f, y1 + 40f, z1 + 0.3f, 0xFFAA00, 0.35f);
        }
    }

    private static void drawShape(Matrix4fc pose, float x1, float y1, float z1, float x2, float y2, float z2, int rgb, float fillA) {
        float r = ((rgb >> 16) & 255) / 255f;
        float g = ((rgb >> 8) & 255) / 255f;
        float b = (rgb & 255) / 255f;
        if (fillA > 0f) addBox(pose, buffer, x1, y1, z1, x2, y2, z2, r, g, b, fillA);
        if (Config.outlines) addEdges(pose, buffer, x1, y1, z1, x2, y2, z2, r, g, b);
        boxCount++;
    }

    private static void addEntities(Minecraft mc, Matrix4fc pose, Vec3 cam) {
        float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 origin = Freecam.isEnabled() ? new Vec3(Freecam.x, Freecam.y, Freecam.z) : mc.player.position();
        int n = 0;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e == mc.player && !Freecam.isEnabled()) continue;

            int rgb;
            if (e instanceof Player) rgb = 0xFF4040;
            else if (e instanceof Enemy) rgb = 0xFF9020;
            else if (e instanceof LivingEntity) rgb = 0x40FF40;
            else if (e instanceof ItemEntity) rgb = 0xFFFF40;
            else continue;

            if (e.distanceToSqr(origin) > 96.0 * 96.0) continue;

            Vec3 off = e.getPosition(pt).subtract(e.position());
            AABB bb = e.getBoundingBox().move(off);
            drawShape(pose,
                    (float) (bb.minX - cam.x), (float) (bb.minY - cam.y), (float) (bb.minZ - cam.z),
                    (float) (bb.maxX - cam.x), (float) (bb.maxY - cam.y), (float) (bb.maxZ - cam.z),
                    rgb, Config.fillAlpha * 0.6f);
            if (++n >= 300) break;
        }
    }

    private static void addEdges(Matrix4fc m, BufferBuilder bf,
                                 float x1, float y1, float z1, float x2, float y2, float z2,
                                 float r, float g, float b) {
        float t = EDGE;
        float[] ys = {y1, y2 - t};
        float[] zs = {z1, z2 - t};
        float[] xs = {x1, x2 - t};
        for (float y : ys) for (float z : zs) addBox(m, bf, x1, y, z, x2, y + t, z + t, r, g, b, 1f); // along X
        for (float x : xs) for (float z : zs) addBox(m, bf, x, y1, z, x + t, y2, z + t, r, g, b, 1f); // along Y
        for (float x : xs) for (float y : ys) addBox(m, bf, x, y, z1, x + t, y + t, z2, r, g, b, 1f); // along Z
    }

    private static void addBox(Matrix4fc m, BufferBuilder bf,
                               float minX, float minY, float minZ,
                               float maxX, float maxY, float maxZ,
                               float r, float g, float b, float a) {
        // Front
        bf.addVertex(m, minX, minY, maxZ).setColor(r, g, b, a);
        bf.addVertex(m, maxX, minY, maxZ).setColor(r, g, b, a);
        bf.addVertex(m, maxX, maxY, maxZ).setColor(r, g, b, a);
        bf.addVertex(m, minX, maxY, maxZ).setColor(r, g, b, a);
        // Back
        bf.addVertex(m, maxX, minY, minZ).setColor(r, g, b, a);
        bf.addVertex(m, minX, minY, minZ).setColor(r, g, b, a);
        bf.addVertex(m, minX, maxY, minZ).setColor(r, g, b, a);
        bf.addVertex(m, maxX, maxY, minZ).setColor(r, g, b, a);
        // Left
        bf.addVertex(m, minX, minY, minZ).setColor(r, g, b, a);
        bf.addVertex(m, minX, minY, maxZ).setColor(r, g, b, a);
        bf.addVertex(m, minX, maxY, maxZ).setColor(r, g, b, a);
        bf.addVertex(m, minX, maxY, minZ).setColor(r, g, b, a);
        // Right
        bf.addVertex(m, maxX, minY, maxZ).setColor(r, g, b, a);
        bf.addVertex(m, maxX, minY, minZ).setColor(r, g, b, a);
        bf.addVertex(m, maxX, maxY, minZ).setColor(r, g, b, a);
        bf.addVertex(m, maxX, maxY, maxZ).setColor(r, g, b, a);
        // Top
        bf.addVertex(m, minX, maxY, maxZ).setColor(r, g, b, a);
        bf.addVertex(m, maxX, maxY, maxZ).setColor(r, g, b, a);
        bf.addVertex(m, maxX, maxY, minZ).setColor(r, g, b, a);
        bf.addVertex(m, minX, maxY, minZ).setColor(r, g, b, a);
        // Bottom
        bf.addVertex(m, minX, minY, minZ).setColor(r, g, b, a);
        bf.addVertex(m, maxX, minY, minZ).setColor(r, g, b, a);
        bf.addVertex(m, maxX, minY, maxZ).setColor(r, g, b, a);
        bf.addVertex(m, minX, minY, maxZ).setColor(r, g, b, a);
    }

    // ------------------------------------------------------------------ drawing phase

    private static void draw(Minecraft client) {
        MeshData built = buffer.build();
        boxCount = 0;
        if (built == null) {
            buffer = null;
            return;
        }
        MeshData.DrawState params = built.drawState();
        VertexFormat format = params.format();

        GpuBuffer vertices = upload(params, format, built);
        drawCall(client, built, params, vertices);

        vertexBuffer.rotate();
        buffer = null;
    }

    private static GpuBuffer upload(MeshData.DrawState params, VertexFormat format, MeshData built) {
        int size = params.vertexCount() * format.getVertexSize();

        if (vertexBuffer == null || vertexBuffer.size() < size) {
            if (vertexBuffer != null) vertexBuffer.close();
            vertexBuffer = new MappableRingBuffer(
                    () -> SpectreClient.MOD_ID + " esp vertex buffer",
                    GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_MAP_WRITE,
                    size);
        }

        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        try (GpuBuffer.MappedView view = encoder.mapBuffer(
                vertexBuffer.currentBuffer().slice(0, built.vertexBuffer().remaining()), false, true)) {
            MemoryUtil.memCopy(built.vertexBuffer(), view.data());
        }
        return vertexBuffer.currentBuffer();
    }

    private static void drawCall(Minecraft client, MeshData built, MeshData.DrawState params, GpuBuffer vertices) {
        GpuBuffer indices;
        VertexFormat.IndexType indexType;

        if (PIPELINE.getVertexFormatMode() == VertexFormat.Mode.QUADS) {
            built.sortQuads(ALLOCATOR, RenderSystem.getProjectionType().vertexSorting());
            indices = PIPELINE.getVertexFormat().uploadImmediateIndexBuffer(built.indexBuffer());
            indexType = built.drawState().indexType();
        } else {
            RenderSystem.AutoStorageIndexBuffer seq = RenderSystem.getSequentialBuffer(PIPELINE.getVertexFormatMode());
            indices = seq.getBuffer(params.indexCount());
            indexType = seq.type();
        }

        GpuBufferSlice transforms = RenderSystem.getDynamicUniforms()
                .writeTransform(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);

        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                () -> SpectreClient.MOD_ID + " esp render pass",
                client.getMainRenderTarget().getColorTextureView(),
                OptionalInt.empty(),
                client.getMainRenderTarget().getDepthTextureView(),
                OptionalDouble.empty())) {
            pass.setPipeline(PIPELINE);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", transforms);
            pass.setVertexBuffer(0, vertices);
            pass.setIndexBuffer(indices, indexType);
            pass.drawIndexed(0, 0, params.indexCount(), 1);
        }

        built.close();
    }

    public static void close() {
        ALLOCATOR.close();
        if (vertexBuffer != null) {
            vertexBuffer.close();
            vertexBuffer = null;
        }
    }
}
