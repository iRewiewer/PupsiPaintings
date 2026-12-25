package dev.pupsilandia.paintings.light;

import dev.pupsilandia.paintings.PaintingFormat;
import dev.pupsilandia.paintings.PaintingLighting;
import dev.pupsilandia.paintings.PupsiPaintings;
import dev.pupsilandia.paintings.entity.CustomPainting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.LongConsumer;

@Mod.EventBusSubscriber(modid = PupsiPaintings.ID)
public final class PaintingLights {
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, PupsiPaintings.ID);
    private static final RegistryObject<PaintingLightBlock> FRAME_LIGHT = BLOCKS.register("painting_light", PaintingLightBlock::new);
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

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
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

    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level && event.getChunk() instanceof LevelChunk chunk) {
            // Forge can fire before the chunk is FULL. Touch blocks only after getChunkNow can return it.
            enqueue(level, chunk.getPos().toLong(), 0);
        }
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            synchronized (PENDING_CHUNKS) {
                PENDING_CHUNKS.remove(level);
            }
        }
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) {
            return;
        }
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
        return level.getDataStorage().computeIfAbsent(LightSources::load, LightSources::new, DATA_NAME);
    }

    private static void reconcileChunk(ServerLevel level, LevelChunk chunk, Map<BlockPos, Integer> wanted) {
        PaintingLightBlock light = FRAME_LIGHT.get();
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

    private static final class LightSources extends SavedData {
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
            for (Tag entry : data.getList("Paintings", Tag.TAG_COMPOUND)) {
                var tag = (CompoundTag) entry;
                int columns = tag.getInt("Columns");
                int rows = tag.getInt("Rows");
                int brightness = tag.getInt("Level");
                int across = tag.getInt("Across");
                if (tag.hasUUID("Owner") && tag.contains("First", Tag.TAG_LONG) && !sources.placements.containsKey(tag.getUUID("Owner"))
                        && columns > 0 && columns <= MAX_FOOTPRINT_SPAN && rows > 0 && rows <= MAX_FOOTPRINT_SPAN
                        && brightness > 0 && brightness <= PaintingLighting.MAX_LEVEL && across >= 0 && across < 4) {
                    sources.add(tag.getUUID("Owner"), new Footprint(BlockPos.of(tag.getLong("First")),
                            Direction.from2DDataValue(across), columns, rows, brightness));
                }
            }
            return sources;
        }

        @Override
        public CompoundTag save(CompoundTag data) {
            var stored = new ListTag();
            placements.forEach((owner, footprint) -> {
                var tag = new CompoundTag();
                tag.putUUID("Owner", owner);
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
            PaintingLightBlock light = FRAME_LIGHT.get();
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
