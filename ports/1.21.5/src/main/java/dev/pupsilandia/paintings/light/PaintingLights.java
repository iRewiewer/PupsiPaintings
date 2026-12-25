package dev.pupsilandia.paintings.light;

import dev.pupsilandia.paintings.PaintingFormat;
import dev.pupsilandia.paintings.PaintingLighting;
import dev.pupsilandia.paintings.PupsiPaintings;
import dev.pupsilandia.paintings.entity.CustomPainting;
import dev.pupsilandia.paintings.platform.PaintingDataFactory;
import dev.pupsilandia.paintings.platform.PaintingNbt;
import dev.pupsilandia.paintings.platform.PaintingSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.LongConsumer;

public final class PaintingLights {
    private static final PaintingDataFactory<LightSources> FACTORY =
            new PaintingDataFactory<>(LightSources::new, LightSources::load);
    private static final String DATA_NAME = PupsiPaintings.ID + "_light_sources";
    private static final int CHUNKS_PER_TICK = 48;
    private static final int CHUNK_READY_RETRIES = 20;
    private static final int REPAIR_INTERVAL = 100;
    // A sub-block offset can put a maximum-size canvas across one additional tile on either axis.
    private static final int MAX_FOOTPRINT_SPAN = PaintingFormat.MAX_BLOCKS + 1;
    private static final int UPDATE_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final Map<ServerLevel, LinkedHashMap<Long, Integer>> PENDING_CHUNKS = new HashMap<>();

    private PaintingLights() {
    }

    public static void refresh(CustomPainting painting) {
        if (painting.lighting().emissionLevel() > 0) {
            track(painting);
        } else {
            untrack(painting);
        }
    }

    public static void track(CustomPainting painting) {
        if (!(painting.level() instanceof ServerLevel level)) {
            return;
        }
        int emissionLevel = painting.lighting().emissionLevel();
        if (emissionLevel > 0) {
            var footprint = new Footprint(painting.coverageStart(), painting.getDirection().getCounterClockWise(),
                    painting.coverageColumns(), painting.coverageRows(), emissionLevel);
            sources(level).update(level, painting.getUUID(), footprint);
            // Refill eligible air after a player or another mod replaces and later clears a light cell.
            if ((painting.tickCount + painting.getId()) % REPAIR_INTERVAL == 0) {
                footprint.forEachChunk(chunkKey -> {
                    var position = new ChunkPos(chunkKey);
                    LevelChunk chunk = level.getChunkSource().getChunkNow(position.x, position.z);
                    if (chunk != null && footprint.hasUnlitAir(level, chunk)) {
                        enqueue(level, chunkKey, 0);
                    }
                });
            }
        }
    }

    public static void untrack(CustomPainting painting) {
        if (painting.level() instanceof ServerLevel level) {
            sources(level).remove(level, painting.getUUID());
        }
    }

    static void onEntityUnload(Entity entity) {
        if (entity instanceof CustomPainting painting && painting.level() instanceof ServerLevel) {
            var reason = painting.getRemovalReason();
            if (reason != null && (reason.shouldDestroy() || reason == Entity.RemovalReason.CHANGED_DIMENSION)) {
                untrack(painting);
            }
        }
    }

    static void onChunkLoad(ServerLevel level, LevelChunk chunk) {
        // Wait until getChunkNow can return the chunk before touching any block states.
        enqueue(level, chunk.getPos().toLong(), 0);
    }

    static void onLevelUnload(ServerLevel level) {
        synchronized (PENDING_CHUNKS) {
            PENDING_CHUNKS.remove(level);
        }
    }

    static void onLevelTick(ServerLevel level) {
        for (var pending : takeBatch(level)) {
            var pos = new ChunkPos(pending.getKey());
            LevelChunk chunk = level.getChunkSource().getChunkNow(pos.x, pos.z);
            if (chunk != null) {
                reconcileChunk(level, chunk, sources(level).wantedIn(pos));
            } else if (pending.getValue() < CHUNK_READY_RETRIES) {
                enqueue(level, pending.getKey(), pending.getValue() + 1);
            }
        }
    }

    private static void enqueue(ServerLevel level, long position, int retries) {
        synchronized (PENDING_CHUNKS) {
            PENDING_CHUNKS.computeIfAbsent(level, ignored -> new LinkedHashMap<>()).merge(position, retries, Math::min);
        }
    }

    private static List<Map.Entry<Long, Integer>> takeBatch(ServerLevel level) {
        synchronized (PENDING_CHUNKS) {
            var pending = PENDING_CHUNKS.get(level);
            if (pending == null) {
                return List.of();
            }
            var batch = new ArrayList<Map.Entry<Long, Integer>>(Math.min(pending.size(), CHUNKS_PER_TICK));
            var entries = pending.entrySet().iterator();
            while (entries.hasNext() && batch.size() < CHUNKS_PER_TICK) {
                batch.add(Map.Entry.copyOf(entries.next()));
                entries.remove();
            }
            if (pending.isEmpty()) {
                PENDING_CHUNKS.remove(level);
            }
            return batch;
        }
    }

    private static LightSources sources(ServerLevel level) {
        return FACTORY.findOrCreate(level.getDataStorage(), DATA_NAME);
    }

    private static void reconcileChunk(ServerLevel level, LevelChunk chunk, Map<BlockPos, Integer> wanted) {
        PaintingLightBlock light = PaintingLightHooks.block();
        var sections = chunk.getSections();
        var cursor = new BlockPos.MutableBlockPos();
        // The block state retains the original air variant even when an owner is removed across an unloaded chunk.
        for (int section = 0; section < sections.length; section++) {
            var blocks = sections[section];
            if (!blocks.maybeHas(state -> state.is(light))) {
                continue;
            }
            int baseY = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(section));
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        if (blocks.getBlockState(x, y, z).is(light)) {
                            cursor.set(chunk.getPos().getMinBlockX() + x, baseY + y, chunk.getPos().getMinBlockZ() + z);
                            Integer brightness = wanted.remove(cursor);
                            reconcileBlock(level, chunk, light, cursor, brightness == null ? 0 : brightness);
                        }
                    }
                }
            }
        }
        wanted.forEach((pos, brightness) -> reconcileBlock(level, chunk, light, pos, brightness));
    }

    private static void reconcileBlock(ServerLevel level, LevelChunk chunk, PaintingLightBlock light, BlockPos pos, int brightness) {
        if (!level.isOutsideBuildHeight(pos)) {
            var current = chunk.getBlockState(pos);
            var next = light.reconcile(current, brightness);
            if (current != next) {
                level.setBlock(pos, next, UPDATE_FLAGS);
            }
        }
    }

    private static final class LightSources extends PaintingSavedData {
        private final Map<UUID, Footprint> placements = new HashMap<>();
        private final Map<Long, Set<UUID>> byChunk = new HashMap<>();

        private void update(ServerLevel level, UUID owner, Footprint next) {
            Footprint previous = placements.get(owner);
            if (next.equals(previous)) {
                return;
            }
            remove(level, owner);
            add(owner, next);
            next.forEachChunk(chunk -> enqueue(level, chunk, 0));
            setDirty();
        }

        private void add(UUID owner, Footprint footprint) {
            placements.put(owner, footprint);
            footprint.forEachChunk(chunk -> byChunk.computeIfAbsent(chunk, ignored -> new HashSet<>()).add(owner));
        }

        private void remove(ServerLevel level, UUID owner) {
            Footprint previous = placements.remove(owner);
            if (previous != null) {
                previous.forEachChunk(chunk -> {
                    var owners = byChunk.get(chunk);
                    owners.remove(owner);
                    if (owners.isEmpty()) {
                        byChunk.remove(chunk);
                    }
                    enqueue(level, chunk, 0);
                });
                setDirty();
            }
        }

        private Map<BlockPos, Integer> wantedIn(ChunkPos chunk) {
            Map<BlockPos, Integer> wanted = new HashMap<>();
            for (UUID owner : byChunk.getOrDefault(chunk.toLong(), Set.of())) {
                placements.get(owner).addLightsIn(chunk, wanted);
            }
            return wanted;
        }

        private static LightSources load(CompoundTag data) {
            var sources = new LightSources();
            for (Tag entry : PaintingNbt.compoundList(data, "Paintings")) {
                if (!(entry instanceof CompoundTag tag)) {
                    continue;
                }
                UUID owner = PaintingNbt.uuid(tag, "Owner");
                int columns = PaintingNbt.intValue(tag, "Columns");
                int rows = PaintingNbt.intValue(tag, "Rows");
                int brightness = PaintingNbt.intValue(tag, "Level");
                int across = PaintingNbt.intValue(tag, "Across");
                if (owner != null && PaintingNbt.hasType(tag, "First", Tag.TAG_LONG) && !sources.placements.containsKey(owner)
                        && columns > 0 && columns <= MAX_FOOTPRINT_SPAN && rows > 0 && rows <= MAX_FOOTPRINT_SPAN
                        && brightness > 0 && brightness <= PaintingLighting.MAX_LEVEL && across >= 0 && across < 4) {
                    sources.add(owner, new Footprint(BlockPos.of(PaintingNbt.longValue(tag, "First")),
                            Direction.from2DDataValue(across), columns, rows, brightness));
                }
            }
            return sources;
        }

        @Override
        protected CompoundTag writePaintingData(CompoundTag data) {
            var stored = new ListTag();
            placements.forEach((owner, footprint) -> {
                var tag = new CompoundTag();
                PaintingNbt.putUuid(tag, "Owner", owner);
                tag.putLong("First", footprint.first.asLong());
                tag.putInt("Across", footprint.across.get2DDataValue());
                tag.putInt("Columns", footprint.columns);
                tag.putInt("Rows", footprint.rows);
                tag.putInt("Level", footprint.level);
                stored.add(tag);
            });
            data.put("Paintings", stored);
            return data;
        }
    }

    private record Footprint(BlockPos first, Direction across, int columns, int rows, int level) {
        private void forEachChunk(LongConsumer visit) {
            long firstChunk = ChunkPos.asLong(first);
            long lastChunk = ChunkPos.asLong(first.relative(across, columns - 1));
            // Even a shifted 17-tile span touches at most two chunks in one axis.
            visit.accept(firstChunk);
            if (lastChunk != firstChunk) {
                visit.accept(lastChunk);
            }
        }

        private void addLightsIn(ChunkPos chunk, Map<BlockPos, Integer> wanted) {
            for (int column = 0; column < columns; column++) {
                BlockPos bottom = first.relative(across, column);
                if (ChunkPos.asLong(bottom) == chunk.toLong()) {
                    for (int row = 0; row < rows; row++) {
                        wanted.merge(bottom.above(row), level, Math::max);
                    }
                }
            }
        }

        private boolean hasUnlitAir(ServerLevel level, LevelChunk chunk) {
            PaintingLightBlock light = PaintingLightHooks.block();
            var cursor = new BlockPos.MutableBlockPos();
            for (int column = 0; column < columns; column++) {
                BlockPos bottom = first.relative(across, column);
                if (!chunk.getPos().equals(new ChunkPos(bottom))) {
                    continue;
                }
                for (int row = 0; row < rows; row++) {
                    cursor.setWithOffset(bottom, 0, row, 0);
                    if (!level.isOutsideBuildHeight(cursor) && light.canIlluminate(chunk.getBlockState(cursor))) {
                        return true;
                    }
                }
            }
            return false;
        }
    }
}
