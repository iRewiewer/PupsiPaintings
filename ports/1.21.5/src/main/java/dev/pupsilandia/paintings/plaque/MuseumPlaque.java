package dev.pupsilandia.paintings.plaque;

import dev.pupsilandia.paintings.platform.PaintingNbt;
import dev.pupsilandia.paintings.PaintingPlaque;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class MuseumPlaque extends BlockEntity {
    static final int MAX_DESCRIPTION_LENGTH = PaintingPlaque.MAX_DESCRIPTION_LENGTH;
    private static final String DESCRIPTION_TAG = "Description";

    private String description = "";
    private UUID revision = UUID.randomUUID();

    MuseumPlaque(BlockPos pos, BlockState state) {
        super(Plaques.BLOCK_ENTITY.get(), pos, state);
    }

    String description() {
        return description;
    }

    UUID revision() {
        return revision;
    }

    void update(String input, int style) {
        description = cleanDescription(input);
        revision = UUID.randomUUID();
        setChanged();
        if (level != null) {
            BlockState current = getBlockState();
            BlockState next = current.setValue(MuseumPlaqueBlock.STYLE, style);
            if (next != current) {
                level.setBlock(worldPosition, next, Block.UPDATE_CLIENTS);
            }
            level.sendBlockUpdated(worldPosition, current, next, Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!description.isEmpty()) {
            tag.putString(DESCRIPTION_TAG, description);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        description = cleanDescription(PaintingNbt.text(tag, DESCRIPTION_TAG));
        revision = UUID.randomUUID();
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    static String cleanDescription(String value) {
        return PaintingPlaque.cleanDescription(value);
    }
}
