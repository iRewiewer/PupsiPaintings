package dev.pupsilandia.paintings;

import dev.pupsilandia.paintings.client.PaintScreen;
import dev.pupsilandia.paintings.client.PaintingAlbumScreen;
import dev.pupsilandia.paintings.client.PaintingsTextures;
import dev.pupsilandia.paintings.client.PlacedPaintingScreen;
import dev.pupsilandia.paintings.easel.EaselEntity;
import dev.pupsilandia.paintings.entity.CustomPainting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import javax.annotation.Nullable;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

public final class PaintNetwork {
    // The vanilla 1.20.1 client-to-server custom payload limit is 32 KiB.
    private static final int CHUNK_BYTES = 24 * 1024;
    private static final int RESPONSE_BUDGET = 4 * 1024 * 1024;
    private static final int RESPONSE_REQUESTS_PER_SECOND = 20;
    private static final String VERSION = "18";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            ResourceLocation.fromNamespaceAndPath(PupsiPaintings.ID, "main"),
            () -> VERSION, VERSION::equals, VERSION::equals);
    // These maps are only accessed on the server thread.
    private static final Map<ServerPlayer, Upload> UPLOADS = new WeakHashMap<>();
    private static final Map<ServerPlayer, ReplyBudget> REPLY_BUDGETS = new WeakHashMap<>();
    private static final Map<ServerPlayer, AppearanceOpened> APPEARANCE_EDITS = new WeakHashMap<>();
    private static final Map<ServerPlayer, HeldEditSession> HELD_EDITS = new WeakHashMap<>();

    private PaintNetwork() {
    }

    static void register() {
        CHANNEL.messageBuilder(ImageChunk.class, 0, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ImageChunk::write).decoder(ImageChunk::read)
                .consumerMainThread((chunk, context) -> receiveUpload(context.get().getSender(), chunk))
                .add();
        CHANNEL.messageBuilder(PaintResult.class, 1, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(PaintResult::write).decoder(PaintResult::read)
                .consumerMainThread((result, context) -> Client.receiveResult(result))
                .add();
        CHANNEL.messageBuilder(ImageRequest.class, 2, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ImageRequest::write).decoder(ImageRequest::read)
                .consumerMainThread((request, context) -> receiveRequest(context.get().getSender(), request))
                .add();
        CHANNEL.messageBuilder(ImageResponse.class, 3, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ImageResponse::write).decoder(ImageResponse::read)
                .consumerMainThread((response, context) -> Client.receiveImage(response))
                .add();
        CHANNEL.messageBuilder(ItemImageRequest.class, 4, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ItemImageRequest::write).decoder(ItemImageRequest::read)
                .consumerMainThread((request, context) -> receiveItemRequest(context.get().getSender(), request))
                .add();
        CHANNEL.messageBuilder(AppearanceOpened.class, 5, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(AppearanceOpened::write).decoder(AppearanceOpened::read)
                .consumerMainThread((edit, context) -> Client.openAppearance(edit))
                .add();
        CHANNEL.messageBuilder(AppearanceUpdate.class, 6, NetworkDirection.PLAY_TO_SERVER)
                .encoder(AppearanceUpdate::write).decoder(AppearanceUpdate::read)
                .consumerMainThread((update, context) -> receiveAppearanceUpdate(context.get().getSender(), update))
                .add();
        CHANNEL.messageBuilder(HeldEditRequest.class, 7, NetworkDirection.PLAY_TO_SERVER)
                .encoder(HeldEditRequest::write).decoder(HeldEditRequest::read)
                .consumerMainThread((request, context) -> receiveHeldEditRequest(context.get().getSender(), request))
                .add();
        CHANNEL.messageBuilder(HeldEditResponse.class, 8, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(HeldEditResponse::write).decoder(HeldEditResponse::read)
                .consumerMainThread((response, context) -> Client.openHeldEdit(response))
                .add();
        CHANNEL.messageBuilder(AlbumTakeRequest.class, 9, NetworkDirection.PLAY_TO_SERVER)
                .encoder(AlbumTakeRequest::write).decoder(AlbumTakeRequest::read)
                .consumerMainThread((request, context) -> {
                    ServerPlayer player = context.get().getSender();
                    if (player != null) {
                        takeAlbumPainting(player, request.hand, request.slot, request.revision, request.index);
                    }
                })
                .add();
        CHANNEL.messageBuilder(AppearanceResult.class, 10, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(AppearanceResult::write).decoder(AppearanceResult::read)
                .consumerMainThread((result, context) -> Client.finishAppearance(result))
                .add();
        CHANNEL.messageBuilder(AlbumMoveRequest.class, 11, NetworkDirection.PLAY_TO_SERVER)
                .encoder(AlbumMoveRequest::write).decoder(AlbumMoveRequest::read)
                .consumerMainThread((request, context) -> {
                    ServerPlayer player = context.get().getSender();
                    if (player != null) {
                        boolean accepted = moveAlbumPainting(player, request.hand, request.slot, request.revision, request.from, request.to);
                        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new AlbumMoveResult(request.requestId, accepted));
                    }
                })
                .add();
        CHANNEL.messageBuilder(AlbumMoveResult.class, 12, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(AlbumMoveResult::write).decoder(AlbumMoveResult::read)
                .consumerMainThread((result, context) -> Client.finishAlbumMove(result))
                .add();
    }

    static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            UPLOADS.remove(player);
            REPLY_BUDGETS.remove(player);
            APPEARANCE_EDITS.remove(player);
            HELD_EDITS.remove(player);
        }
    }

    public static UUID paint(InteractionHand hand, int widthPixels, int heightPixels, byte[] png, String title) {
        return paint(hand, widthPixels, heightPixels, png, title, PaintingLighting.NORMAL);
    }

    public static UUID paint(InteractionHand hand, int widthPixels, int heightPixels, byte[] png, String title,
                             PaintingLighting lighting) {
        return paint(hand, widthPixels, heightPixels, png, title, lighting, PaintingFraming.NONE);
    }

    public static UUID paint(InteractionHand hand, int widthPixels, int heightPixels, byte[] png, String title,
                             PaintingLighting lighting, PaintingFraming framing) {
        return paint(hand, widthPixels, heightPixels, png, title, lighting, framing, PaintingPanels.SINGLE);
    }

    public static UUID paint(InteractionHand hand, int widthPixels, int heightPixels, byte[] png, String title,
                             PaintingLighting lighting, PaintingFraming framing, PaintingPanels panels) {
        return paint(hand, widthPixels, heightPixels, png, title, lighting, framing, panels, PaintingPlaque.NONE, 0);
    }

    public static UUID paint(InteractionHand hand, int widthPixels, int heightPixels, byte[] png, String title,
                             PaintingLighting lighting, PaintingFraming framing, PaintingPanels panels,
                             PaintingPlaque plaque, int plaquePanel) {
        return sendUpload(hand, null, widthPixels, heightPixels, png, title, lighting, framing, panels, plaque, plaquePanel);
    }

    public static void requestHeldEdit(InteractionHand hand) {
        Client.requestHeldEdit(hand);
    }

    public static UUID updateHeldPainting(InteractionHand hand, UUID editId, int widthPixels, int heightPixels,
                                          byte[] png, String title, PaintingLighting lighting, PaintingFraming framing,
                                          PaintingPlaque plaque) {
        return sendUpload(hand, editId, widthPixels, heightPixels, png, title, lighting, framing, PaintingPanels.SINGLE, plaque, 0);
    }

    private static UUID sendUpload(InteractionHand hand, @Nullable UUID editId, int widthPixels, int heightPixels,
                                   byte[] png, String title, PaintingLighting lighting, PaintingFraming framing,
                                   PaintingPanels panels, PaintingPlaque plaque, int plaquePanel) {
        UUID attempt = UUID.randomUUID();
        String cleanTitle = PaintingItem.sanitizeTitle(title);
        Appearance appearance = new Appearance(lighting, framing);
        for (int offset = 0; offset < png.length; offset += CHUNK_BYTES) {
            byte[] data = Arrays.copyOfRange(png, offset, Math.min(offset + CHUNK_BYTES, png.length));
            CHANNEL.sendToServer(new ImageChunk(attempt, hand, widthPixels, heightPixels, png.length, offset,
                    offset == 0 ? editId : null, cleanTitle, appearance, panels, plaque, plaquePanel, data));
        }
        return attempt;
    }

    public static void requestImage(int entityId, UUID imageId) {
        if (Client.hasChannel()) {
            CHANNEL.sendToServer(new ImageRequest(entityId, imageId));
        }
    }

    public static void requestItemImage(UUID imageId) {
        if (Client.hasChannel()) {
            CHANNEL.sendToServer(new ItemImageRequest(imageId));
        }
    }

    public static void takeAlbumPainting(InteractionHand hand, int slot, UUID revision, int index) {
        if (Client.hasChannel()) {
            CHANNEL.sendToServer(new AlbumTakeRequest(hand, slot, revision, index));
        }
    }

    public static boolean moveAlbumPainting(InteractionHand hand, int slot, UUID revision, int from, int to, UUID requestId) {
        if (!Client.hasChannel()) {
            return false;
        }
        CHANNEL.sendToServer(new AlbumMoveRequest(hand, slot, revision, from, to, requestId));
        return true;
    }

    static boolean moveAlbumPainting(ServerPlayer player, InteractionHand hand, int slot, UUID revision, int from, int to) {
        ItemStack album = heldAlbum(player, hand, slot, revision);
        if (album.isEmpty() || !PaintingAlbumItem.move(album, from, to)) {
            return false;
        }
        player.getInventory().setChanged();
        player.inventoryMenu.broadcastChanges();
        return true;
    }

    private static ItemStack heldAlbum(ServerPlayer player, InteractionHand hand, int slot, UUID revision) {
        if (!player.isAlive() || player.isSpectator() || player.containerMenu != player.inventoryMenu
                || slot != heldSlot(player.getInventory(), hand)) {
            return ItemStack.EMPTY;
        }
        ItemStack album = player.getItemInHand(hand);
        // A delayed request must not affect a different painting at the same ordinal.
        return revision.equals(PaintingAlbumItem.revision(album)) ? album : ItemStack.EMPTY;
    }

    static boolean takeAlbumPainting(ServerPlayer player, InteractionHand hand, int slot, UUID revision, int index) {
        ItemStack album = heldAlbum(player, hand, slot, revision);
        if (album.isEmpty()) {
            return false;
        }
        ItemStack painting = PaintingAlbumItem.painting(album, index);
        if (painting.isEmpty()) {
            return false;
        }

        Inventory inventory = player.getInventory();
        int destination = inventory.getSlotWithRemainingSpace(painting);
        if (destination < 0) {
            destination = inventory.getFreeSlot();
        }
        // Inventory.add can consume an undelivered stack in Creative. Require room first.
        if (destination < 0 || !inventory.add(destination, painting)) {
            player.displayClientMessage(Component.translatable("message.pupsipaintings.album_inventory_full"), true);
            return false;
        }
        PaintingAlbumItem.remove(album, index);
        player.inventoryMenu.broadcastChanges();
        return true;
    }

    public static void openAppearance(ServerPlayer player, CustomPainting painting) {
        var editor = new AppearanceOpened(painting.getId(), painting.getUUID(), UUID.randomUUID(), DisplaySettings.of(painting));
        APPEARANCE_EDITS.put(player, editor);
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), editor);
    }

    public static boolean updateAppearance(UUID editId, UUID requestId, DisplaySettings settings) {
        if (!Client.hasChannel()) {
            return false;
        }
        CHANNEL.sendToServer(new AppearanceUpdate(editId, requestId, settings));
        return true;
    }

    private static void receiveAppearanceUpdate(@Nullable ServerPlayer player, AppearanceUpdate update) {
        if (player == null) {
            return;
        }
        var result = new AppearanceResult(update.requestId, applyAppearance(player, update));
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), result);
    }

    private static AppearanceStatus applyAppearance(ServerPlayer player, AppearanceUpdate update) {
        AppearanceOpened editor = APPEARANCE_EDITS.get(player);
        if (editor == null || !editor.editId.equals(update.editId)) {
            return AppearanceStatus.EXPIRED;
        }
        // Check the original settings so a second editor cannot silently overwrite a newer change.
        if (!(player.serverLevel().getEntity(editor.entityId) instanceof CustomPainting painting)
                || !painting.getUUID().equals(editor.paintingId) || !painting.canEditAppearance(player)
                || !editor.settings.equals(DisplaySettings.of(painting))) {
            APPEARANCE_EDITS.remove(player);
            return AppearanceStatus.EXPIRED;
        }
        DisplaySettings proposed = update.settings;
        if (!painting.trySetOffset(player, proposed.offset)) {
            return AppearanceStatus.BLOCKED;
        }
        painting.setLighting(proposed.lighting);
        painting.setFraming(proposed.framing);
        painting.setPlaque(proposed.plaque);
        APPEARANCE_EDITS.remove(player);
        return AppearanceStatus.SAVED;
    }

    private static void receiveHeldEditRequest(@Nullable ServerPlayer player, HeldEditRequest request) {
        if (player == null) {
            return;
        }
        ReplyBudget budget = reserveRequest(player);
        if (budget == null || budget.remainingBytes < PaintingFormat.MAX_IMAGE_BYTES) {
            return;
        }
        if (player.isSpectator()) {
            showOutcome(player, PaintOutcome.SPECTATOR);
            return;
        }
        if (!player.isAlive() || request.slot != heldSlot(player.getInventory(), request.hand)
                || !request.imageId.equals(PaintingItem.imageId(player.getItemInHand(request.hand)))) {
            showOutcome(player, PaintOutcome.HELD_EDIT_EXPIRED);
            return;
        }
        HeldEditOpened edit = beginHeldEdit(player, request.hand);
        if (edit == null) {
            showOutcome(player, PaintOutcome.MISSING_IMAGE);
            return;
        }
        budget.remainingBytes -= edit.png.length;
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new HeldEditResponse(request.requestId, edit));
    }

    @Nullable
    static HeldEditOpened beginHeldEdit(ServerPlayer player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        UUID imageId = PaintingItem.imageId(stack);
        if (!player.isAlive() || player.isSpectator() || stack.isEmpty() || imageId == null) {
            return null;
        }
        byte[] png = PaintingStore.find(player.serverLevel().getServer(), imageId);
        if (png == null || png.length > PaintingFormat.MAX_IMAGE_BYTES) {
            return null;
        }
        UUID editId = UUID.randomUUID();
        int slot = heldSlot(player.getInventory(), hand);
        HELD_EDITS.put(player, new HeldEditSession(editId, hand, slot, stack, stack.copy()));
        return new HeldEditOpened(editId, hand, slot, imageId, PaintingItem.widthPixels(stack),
                PaintingItem.heightPixels(stack), PaintingItem.title(stack), PaintingItem.lighting(stack),
                PaintingItem.framing(stack), PaintingItem.plaque(stack), png);
    }

    @Nullable
    private static HeldEditSession currentHeldEdit(ServerPlayer player, InteractionHand hand, UUID editId) {
        HeldEditSession session = HELD_EDITS.get(player);
        if (session == null || !session.editId.equals(editId) || session.hand != hand) {
            return null;
        }
        ItemStack stack = player.getItemInHand(hand);
        if (!player.isAlive() || heldSlot(player.getInventory(), hand) != session.slot
                || stack != session.original || !ItemStack.matches(stack, session.snapshot)) {
            HELD_EDITS.remove(player);
            return null;
        }
        return session;
    }

    private static int heldSlot(Inventory inventory, InteractionHand hand) {
        return hand == InteractionHand.MAIN_HAND ? inventory.selected : Inventory.SLOT_OFFHAND;
    }

    private static void receiveUpload(ServerPlayer player, ImageChunk chunk) {
        if (player == null) {
            return;
        }
        if (chunk.offset == 0) {
            UPLOADS.remove(player);
            if (player.isSpectator()) {
                reply(player, chunk.attempt, PaintOutcome.SPECTATOR);
                return;
            }
            if (chunk.editId != null && currentHeldEdit(player, chunk.hand, chunk.editId) == null) {
                reply(player, chunk.attempt, PaintOutcome.HELD_EDIT_EXPIRED);
                return;
            }
            if (chunk.editId == null && !player.getAbilities().instabuild && PaintSetItem.findSupply(player, chunk.hand) < 0) {
                reply(player, chunk.attempt, PaintOutcome.REQUIRES_PAINT_SET);
                return;
            }
            if (chunk.total < 33 || chunk.total > PaintingFormat.MAX_IMAGE_BYTES
                    || !PaintingFormat.isWallSize(chunk.width, chunk.height)) {
                reply(player, chunk.attempt, PaintOutcome.INVALID_IMAGE);
                return;
            }
            if (chunk.panels == null || !chunk.panels.fits(chunk.width, chunk.height) || chunk.plaquePanel >= chunk.panels.count()
                    || (chunk.plaquePanel < 0)
                    || (chunk.editId != null && chunk.panels != PaintingPanels.SINGLE)) {
                reply(player, chunk.attempt, PaintOutcome.INVALID_PANELS);
                return;
            }
            UPLOADS.put(player, new Upload(chunk));
        }

        Upload upload = UPLOADS.get(player);
        if (upload == null || !upload.attempt.equals(chunk.attempt)) {
            return;
        }
        if (!upload.append(chunk)) {
            UPLOADS.remove(player);
            reply(player, chunk.attempt, PaintOutcome.INVALID_IMAGE);
            return;
        }
        if (upload.received != upload.png.length) {
            return;
        }

        UPLOADS.remove(player);
        PaintOutcome outcome = upload.editId == null
                ? createPainting(player, upload.hand, upload.width, upload.height, upload.png,
                        upload.title, upload.appearance.lighting, upload.appearance.framing, upload.panels,
                        upload.plaque, upload.plaquePanel)
                : applyHeldEdit(player, upload.hand, upload.editId, upload.width, upload.height, upload.png,
                        upload.title, upload.appearance.lighting, upload.appearance.framing, upload.plaque);
        reply(player, chunk.attempt, outcome);
    }

    static PaintOutcome applyHeldEdit(ServerPlayer player, InteractionHand hand, UUID editId,
                                     int width, int height, byte[] png, String title, PaintingLighting lighting,
                                     PaintingFraming framing) {
        return applyHeldEdit(player, hand, editId, width, height, png, title, lighting, framing, null);
    }

    static PaintOutcome applyHeldEdit(ServerPlayer player, InteractionHand hand, UUID editId,
                                     int width, int height, byte[] png, String title, PaintingLighting lighting,
                                     PaintingFraming framing, @Nullable PaintingPlaque plaque) {
        if (player.isSpectator()) {
            return PaintOutcome.SPECTATOR;
        }
        HeldEditSession session = currentHeldEdit(player, hand, editId);
        if (session == null) {
            return PaintOutcome.HELD_EDIT_EXPIRED;
        }
        if (!PaintingFormat.isWallSize(width, height)) {
            return PaintOutcome.INVALID_IMAGE;
        }
        UUID imageId = PaintingItem.imageId(session.original);
        if (imageId == null) {
            return PaintOutcome.HELD_EDIT_EXPIRED;
        }
        var server = player.serverLevel().getServer();
        byte[] originalPng = PaintingStore.find(server, imageId);
        if (originalPng == null) {
            return PaintOutcome.MISSING_IMAGE;
        }
        BufferedImage uploaded = decodePng(png);
        if (uploaded == null) {
            return PaintOutcome.INVALID_IMAGE;
        }
        // Artwork can be shared by other inventory stacks and placed copies. Keep its saved bytes immutable.
        if (!Arrays.equals(originalPng, png) && !samePixels(uploaded, decodePng(originalPng))) {
            imageId = PaintingStore.add(server, png);
        }
        var inventory = player.getInventory();
        ItemStack replacement = PaintingItem.replaceArtwork(session.original, imageId, width, height, title, lighting, framing);
        if (plaque != null) {
            PaintingItem.withPlaque(replacement, plaque);
        }
        inventory.setItem(session.slot, replacement);
        inventory.setChanged();
        player.containerMenu.broadcastChanges();
        HELD_EDITS.remove(player);
        return PaintOutcome.UPDATED;
    }

    private static boolean samePixels(BufferedImage first, @Nullable BufferedImage second) {
        int width = first.getWidth();
        int height = first.getHeight();
        if (second == null || second.getWidth() != width || second.getHeight() != height) {
            return false;
        }
        int[] firstRow = new int[width];
        int[] secondRow = new int[width];
        for (int y = 0; y < height; y++) {
            first.getRGB(0, y, width, 1, firstRow, 0, width);
            second.getRGB(0, y, width, 1, secondRow, 0, width);
            for (int x = 0; x < width; x++) {
                if (firstRow[x] != secondRow[x] && (firstRow[x] >>> 24 != 0 || secondRow[x] >>> 24 != 0)) {
                    return false;
                }
            }
        }
        return true;
    }

    static PaintOutcome createPainting(ServerPlayer player, InteractionHand preferredHand,
                                       int width, int height, byte[] png, String title) {
        return createPainting(player, preferredHand, width, height, png, title, PaintingLighting.NORMAL);
    }

    static PaintOutcome createPainting(ServerPlayer player, InteractionHand preferredHand,
                                       int width, int height, byte[] png, String title, PaintingLighting lighting) {
        return createPainting(player, preferredHand, width, height, png, title, lighting, PaintingFraming.NONE);
    }

    static PaintOutcome createPainting(ServerPlayer player, InteractionHand preferredHand,
                                       int width, int height, byte[] png, String title, PaintingLighting lighting,
                                       PaintingFraming framing) {
        return createPainting(player, preferredHand, width, height, png, title, lighting, framing, PaintingPanels.SINGLE);
    }

    static PaintOutcome createPainting(ServerPlayer player, InteractionHand preferredHand,
                                       int width, int height, byte[] png, String title, PaintingLighting lighting,
                                       PaintingFraming framing, PaintingPanels panels) {
        return createPainting(player, preferredHand, width, height, png, title, lighting, framing, panels, PaintingPlaque.NONE, 0);
    }

    static PaintOutcome createPainting(ServerPlayer player, InteractionHand preferredHand,
                                       int width, int height, byte[] png, String title, PaintingLighting lighting,
                                       PaintingFraming framing, PaintingPanels panels, PaintingPlaque plaque, int plaquePanel) {
        if (player.isSpectator()) {
            return PaintOutcome.SPECTATOR;
        }
        boolean creative = player.getAbilities().instabuild;
        int supplySlot = creative ? -1 : PaintSetItem.findSupply(player, preferredHand);
        if (!creative && supplySlot < 0) {
            return PaintOutcome.REQUIRES_PAINT_SET;
        }
        if (!PaintingFormat.isWallSize(width, height)) {
            return PaintOutcome.INVALID_IMAGE;
        }
        if (plaquePanel < 0 || plaquePanel >= panels.count()) {
            return PaintOutcome.INVALID_PANELS;
        }
        BufferedImage artwork = decodePng(png);
        if (artwork == null) {
            return PaintOutcome.INVALID_IMAGE;
        }
        if (panels != PaintingPanels.SINGLE) {
            if (!panels.fits(width, height) || artwork.getWidth() != width || artwork.getHeight() != height) {
                return PaintOutcome.INVALID_PANELS;
            }
            return createPanels(player, artwork, title, lighting, framing, panels, plaque, plaquePanel, supplySlot);
        }
        UUID imageId = PaintingStore.add(player.serverLevel().getServer(), png);
        var stack = PaintingItem.create(imageId, width, height, title, player.getGameProfile().getName(), lighting, framing);
        PaintingItem.withPlaque(stack, plaque);
        // Inventory.add silently clears an unplaced stack when the player is in Creative.
        var inventory = player.getInventory();
        int slot = inventory.getFreeSlot();
        if (slot < 0 && supplySlot >= 0 && inventory.getItem(supplySlot).getCount() == 1) {
            slot = supplySlot;
        }
        if (slot >= 0) {
            consumeSupply(inventory, supplySlot);
            inventory.setItem(slot, stack);
            inventory.setChanged();
            return PaintOutcome.CREATED;
        }

        var dropped = player.spawnAtLocation(stack);
        if (dropped == null || !dropped.isAddedToWorld()) {
            return PaintOutcome.GIVE_FAILED;
        }
        consumeSupply(inventory, supplySlot);
        inventory.setChanged();
        return PaintOutcome.DROPPED;
    }

    private static void consumeSupply(Inventory inventory, int supplySlot) {
        if (supplySlot >= 0) {
            inventory.getItem(supplySlot).shrink(1);
        }
    }

    private static PaintOutcome createPanels(ServerPlayer player, BufferedImage artwork, String title,
                                             PaintingLighting lighting, PaintingFraming framing, PaintingPanels panels,
                                             PaintingPlaque plaque, int plaquePanel, int supplySlot) {
        Inventory inventory = player.getInventory();
        int[] slots = new int[panels.count()];
        int available = 0;
        for (int slot = 0; slot < Inventory.INVENTORY_SIZE && available < slots.length; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.isEmpty() || (slot == supplySlot && stack.getCount() == 1)) {
                slots[available++] = slot;
            }
        }
        if (available < slots.length) {
            return PaintOutcome.PANEL_INVENTORY_FULL;
        }

        int width = artwork.getWidth();
        int height = artwork.getHeight();
        int span = (panels.vertical() ? height : width) / PaintingFormat.PIXELS_PER_BLOCK;
        int[] spans = panels.panelSpans(span);
        byte[][] images = new byte[spans.length][];
        int start = 0;
        for (int index = 0; index < spans.length; index++) {
            int pixels = spans[index] * PaintingFormat.PIXELS_PER_BLOCK;
            BufferedImage panel = panels.vertical() ? artwork.getSubimage(0, start, width, pixels)
                    : artwork.getSubimage(start, 0, pixels, height);
            try (var output = new ByteArrayOutputStream()) {
                if (!ImageIO.write(panel, "png", output) || output.size() > PaintingFormat.MAX_IMAGE_BYTES) {
                    return PaintOutcome.INVALID_IMAGE;
                }
                images[index] = output.toByteArray();
            } catch (IOException error) {
                return PaintOutcome.INVALID_IMAGE;
            }
            start += pixels;
        }

        // Encode all panels and reserve inventory room before creating anything or using the Paint Set.
        ItemStack[] paintings = new ItemStack[spans.length];
        for (int index = 0; index < spans.length; index++) {
            int pixels = spans[index] * PaintingFormat.PIXELS_PER_BLOCK;
            UUID imageId = PaintingStore.add(player.serverLevel().getServer(), images[index]);
            String suffix = " [" + (index + 1) + "/" + spans.length + "]";
            String panelTitle = title.isBlank() ? "Panel" : title;
            int limit = Math.min(panelTitle.length(), PaintingItem.MAX_TITLE_LENGTH - suffix.length());
            panelTitle = PaintingItem.sanitizeTitle(panelTitle.substring(0, limit)) + suffix;
            paintings[index] = PaintingItem.create(imageId, panels.vertical() ? width : pixels,
                    panels.vertical() ? pixels : height, panelTitle, player.getGameProfile().getName(), lighting, framing);
            if (index == plaquePanel) {
                PaintingItem.withPlaque(paintings[index], plaque);
            }
        }
        consumeSupply(inventory, supplySlot);
        for (int index = 0; index < paintings.length; index++) {
            inventory.setItem(slots[index], paintings[index]);
        }
        inventory.setChanged();
        return PaintOutcome.PANELS_CREATED;
    }

    @Nullable
    private static BufferedImage decodePng(byte[] png) {
        if (!PaintingFormat.hasSupportedPngHeader(png)) {
            return null;
        }
        var reader = ImageIO.getImageReadersByFormatName("png").next();
        try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(png))) {
            reader.setInput(input, true, true);
            return reader.read(0);
        } catch (IOException | RuntimeException error) {
            return null;
        } finally {
            reader.dispose();
        }
    }

    private static void receiveRequest(ServerPlayer player, ImageRequest request) {
        if (player == null) {
            return;
        }
        Entity entity = player.serverLevel().getEntity(request.entityId);
        if (!request.imageId.equals(displayImage(entity))) {
            return;
        }
        var separation = player.position().subtract(entity.position());
        int trackingDistance = player.serverLevel().getServer()
                .getScaledTrackingDistance(entity.getType().clientTrackingRange() * 16);
        if (separation.horizontalDistanceSqr() > (double) trackingDistance * trackingDistance) {
            return;
        }

        ReplyBudget budget = reserveRequest(player);
        if (budget != null) {
            sendImage(player, request.imageId, budget);
        }
    }

    @Nullable
    private static UUID displayImage(@Nullable Entity entity) {
        if (entity instanceof CustomPainting painting) {
            return painting.imageId();
        }
        if (entity instanceof EaselEntity easel) {
            return easel.imageId();
        }
        return null;
    }

    private static void receiveItemRequest(@Nullable ServerPlayer player, ItemImageRequest request) {
        if (player == null) {
            return;
        }
        ReplyBudget budget = reserveRequest(player);
        if (budget != null && hasAccessibleItemImage(player, request.imageId)) {
            sendImage(player, request.imageId, budget);
        }
    }

    static boolean hasAccessibleItemImage(ServerPlayer player, UUID imageId) {
        for (InteractionHand hand : InteractionHand.values()) {
            for (ItemStack painting : PaintingAlbumItem.paintings(player.getItemInHand(hand))) {
                if (imageId.equals(PaintingItem.imageId(painting))) {
                    return true;
                }
            }
        }
        var inventory = player.getInventory();
        for (int index = 0; index < inventory.getContainerSize(); index++) {
            if (imageId.equals(PaintingItem.imageId(inventory.getItem(index)))) {
                return true;
            }
        }

        var menu = player.containerMenu;
        if (imageId.equals(PaintingItem.imageId(menu.getCarried()))) {
            return true;
        }
        if (!menu.stillValid(player)) {
            return false;
        }
        for (Slot slot : menu.slots) {
            if (slot.isActive() && imageId.equals(PaintingItem.imageId(slot.getItem()))) {
                return true;
            }
        }
        return false;
    }

    @Nullable
    private static ReplyBudget reserveRequest(ServerPlayer player) {
        ReplyBudget budget = REPLY_BUDGETS.computeIfAbsent(player, ignored -> new ReplyBudget());
        int now = player.tickCount;
        if (now - budget.windowStart >= 20) {
            budget.windowStart = now;
            budget.remainingBytes = RESPONSE_BUDGET;
            budget.remainingRequests = RESPONSE_REQUESTS_PER_SECOND;
        }
        if (budget.remainingBytes <= 0 || budget.remainingRequests <= 0) {
            return null;
        }
        budget.remainingRequests--;
        return budget;
    }

    private static void sendImage(ServerPlayer player, UUID imageId, ReplyBudget budget) {
        byte[] image = PaintingStore.find(player.serverLevel().getServer(), imageId);
        int responseCost = image == null ? 0 : image.length;
        if (responseCost > budget.remainingBytes) {
            return;
        }
        budget.remainingBytes -= responseCost;
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new ImageResponse(imageId, image == null ? new byte[0] : image));
    }

    private static void reply(ServerPlayer player, UUID attempt, PaintOutcome outcome) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new PaintResult(attempt, outcome.accepted, outcome.message()));
    }

    private static void showOutcome(ServerPlayer player, PaintOutcome outcome) {
        player.displayClientMessage(outcome.message(), true);
    }

    enum PaintOutcome {
        CREATED(true, "painting_created"),
        PANELS_CREATED(true, "panels_created"),
        DROPPED(true, "painting_dropped"),
        UPDATED(true, "painting_updated"),
        INVALID_IMAGE(false, "invalid_image"),
        INVALID_PANELS(false, "invalid_panels"),
        PANEL_INVENTORY_FULL(false, "panel_inventory_full"),
        REQUIRES_PAINT_SET(false, "requires_paint_set"),
        SPECTATOR(false, "spectator"),
        HELD_EDIT_EXPIRED(false, "held_edit_expired"),
        MISSING_IMAGE(false, "missing_image"),
        GIVE_FAILED(false, "give_failed");

        private final boolean accepted;
        private final String messageKey;

        PaintOutcome(boolean accepted, String messageKey) {
            this.accepted = accepted;
            this.messageKey = messageKey;
        }

        private Component message() {
            return Component.translatable("message.pupsipaintings." + messageKey);
        }
    }

    private static final class Client {
        @Nullable
        private static UUID pendingHeldEdit;

        private static boolean hasChannel() {
            var listener = Minecraft.getInstance().getConnection();
            return listener != null && CHANNEL.isRemotePresent(listener.getConnection());
        }

        private static void requestHeldEdit(InteractionHand hand) {
            var minecraft = Minecraft.getInstance();
            var player = minecraft.player;
            if (player == null || minecraft.screen != null || !hasChannel()) {
                return;
            }
            UUID imageId = PaintingItem.imageId(player.getItemInHand(hand));
            if (imageId != null) {
                pendingHeldEdit = UUID.randomUUID();
                CHANNEL.sendToServer(new HeldEditRequest(pendingHeldEdit, hand, heldSlot(player.getInventory(), hand), imageId));
            }
        }

        private static void openHeldEdit(HeldEditResponse response) {
            if (!response.requestId.equals(pendingHeldEdit)) {
                return;
            }
            pendingHeldEdit = null;
            var minecraft = Minecraft.getInstance();
            var player = minecraft.player;
            HeldEditOpened edit = response.edit;
            if (player != null && minecraft.screen == null && !player.isSpectator()
                    && edit.slot == heldSlot(player.getInventory(), edit.hand)
                    && edit.imageId.equals(PaintingItem.imageId(player.getItemInHand(edit.hand)))) {
                PaintScreen.openHeld(edit.hand, edit.editId, edit.width, edit.height, edit.title, edit.lighting,
                        edit.framing, edit.plaque, edit.png);
            }
        }

        private static void receiveResult(PaintResult result) {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.screen instanceof PaintScreen paintScreen) {
                paintScreen.paintFinished(result.attempt, result.accepted, result.message);
            } else if (minecraft.player != null) {
                minecraft.player.displayClientMessage(result.message, true);
            }
        }

        private static void receiveImage(ImageResponse response) {
            PaintingsTextures.accept(response.imageId, response.png);
        }

        private static void openAppearance(AppearanceOpened edit) {
            var minecraft = Minecraft.getInstance();
            if (minecraft.level != null && minecraft.screen == null
                    && minecraft.level.getEntity(edit.entityId) instanceof CustomPainting painting
                    && painting.getUUID().equals(edit.paintingId)) {
                PlacedPaintingScreen.open(painting, edit.editId, edit.settings);
            }
        }

        private static void finishAppearance(AppearanceResult result) {
            if (Minecraft.getInstance().screen instanceof PlacedPaintingScreen screen) {
                screen.finishApply(result.requestId, result.status);
            }
        }

        private static void finishAlbumMove(AlbumMoveResult result) {
            if (Minecraft.getInstance().screen instanceof PaintingAlbumScreen screen) {
                screen.finishMove(result.requestId, result.accepted);
            }
        }
    }

    private static final class ReplyBudget {
        private int windowStart;
        private int remainingBytes = RESPONSE_BUDGET;
        private int remainingRequests = RESPONSE_REQUESTS_PER_SECOND;
    }

    private static final class Upload {
        private final UUID attempt;
        @Nullable private final UUID editId;
        private final InteractionHand hand;
        private final int width;
        private final int height;
        private final String title;
        private final Appearance appearance;
        private final PaintingPanels panels;
        private final PaintingPlaque plaque;
        private final int plaquePanel;
        private final byte[] png;
        private int received;

        private Upload(ImageChunk firstChunk) {
            attempt = firstChunk.attempt;
            editId = firstChunk.editId;
            hand = firstChunk.hand;
            width = firstChunk.width;
            height = firstChunk.height;
            title = firstChunk.title;
            appearance = firstChunk.appearance;
            panels = firstChunk.panels;
            plaque = firstChunk.plaque;
            plaquePanel = firstChunk.plaquePanel;
            png = new byte[firstChunk.total];
        }

        private boolean append(ImageChunk chunk) {
            if (chunk.offset != received || chunk.total != png.length || chunk.hand != hand
                    || chunk.width != width || chunk.height != height || chunk.data.length == 0
                    || chunk.data.length > png.length - received) {
                return false;
            }
            System.arraycopy(chunk.data, 0, png, received, chunk.data.length);
            received += chunk.data.length;
            return true;
        }
    }

    private record ImageChunk(UUID attempt, InteractionHand hand, int width, int height, int total, int offset,
                              @Nullable UUID editId, String title, Appearance appearance, @Nullable PaintingPanels panels,
                              PaintingPlaque plaque, int plaquePanel, byte[] data) {
        private static ImageChunk read(FriendlyByteBuf buffer) {
            UUID attempt = buffer.readUUID();
            InteractionHand hand = buffer.readEnum(InteractionHand.class);
            int width = buffer.readUnsignedShort();
            int height = buffer.readUnsignedShort();
            int total = buffer.readVarInt();
            int offset = buffer.readVarInt();
            UUID editId = null;
            String title = "";
            Appearance appearance = Appearance.DEFAULT;
            PaintingPanels panels = PaintingPanels.SINGLE;
            PaintingPlaque plaque = PaintingPlaque.NONE;
            int plaquePanel = 0;
            if (offset == 0) {
                if (buffer.readBoolean()) {
                    editId = buffer.readUUID();
                }
                title = buffer.readUtf(PaintingItem.MAX_TITLE_LENGTH);
                appearance = Appearance.read(buffer);
                panels = PaintingPanels.byNetworkId(buffer.readUnsignedByte());
                plaque = PaintingPlaque.read(buffer);
                if (plaque.enabled()) {
                    plaquePanel = buffer.readUnsignedByte();
                }
            }
            return new ImageChunk(attempt, hand, width, height, total, offset, editId, title, appearance, panels,
                    plaque, plaquePanel, buffer.readByteArray(CHUNK_BYTES));
        }

        private void write(FriendlyByteBuf buffer) {
            buffer.writeUUID(attempt);
            buffer.writeEnum(hand);
            buffer.writeShort(width);
            buffer.writeShort(height);
            buffer.writeVarInt(total);
            buffer.writeVarInt(offset);
            if (offset == 0) {
                buffer.writeBoolean(editId != null);
                if (editId != null) {
                    buffer.writeUUID(editId);
                }
                buffer.writeUtf(title, PaintingItem.MAX_TITLE_LENGTH);
                appearance.write(buffer);
                buffer.writeByte(panels.networkId());
                plaque.write(buffer);
                if (plaque.enabled()) {
                    buffer.writeByte(plaquePanel);
                }
            }
            buffer.writeByteArray(data);
        }
    }

    private record HeldEditSession(UUID editId, InteractionHand hand, int slot, ItemStack original, ItemStack snapshot) {
    }

    record HeldEditOpened(UUID editId, InteractionHand hand, int slot, UUID imageId, int width, int height,
                          String title, PaintingLighting lighting, PaintingFraming framing, PaintingPlaque plaque, byte[] png) {
    }

    private record HeldEditRequest(UUID requestId, InteractionHand hand, int slot, UUID imageId) {
        private static HeldEditRequest read(FriendlyByteBuf buffer) {
            return new HeldEditRequest(buffer.readUUID(), buffer.readEnum(InteractionHand.class),
                    buffer.readUnsignedByte(), buffer.readUUID());
        }

        private void write(FriendlyByteBuf buffer) {
            buffer.writeUUID(requestId);
            buffer.writeEnum(hand);
            buffer.writeByte(slot);
            buffer.writeUUID(imageId);
        }
    }

    private record HeldEditResponse(UUID requestId, HeldEditOpened edit) {
        private static HeldEditResponse read(FriendlyByteBuf buffer) {
            UUID requestId = buffer.readUUID();
            UUID editId = buffer.readUUID();
            InteractionHand hand = buffer.readEnum(InteractionHand.class);
            int slot = buffer.readUnsignedByte();
            UUID imageId = buffer.readUUID();
            int width = buffer.readUnsignedShort();
            int height = buffer.readUnsignedShort();
            String title = buffer.readUtf(PaintingItem.MAX_TITLE_LENGTH);
            Appearance appearance = Appearance.read(buffer);
            PaintingPlaque plaque = PaintingPlaque.read(buffer);
            byte[] png = buffer.readByteArray(PaintingFormat.MAX_IMAGE_BYTES);
            return new HeldEditResponse(requestId, new HeldEditOpened(editId, hand, slot, imageId, width, height,
                    title, appearance.lighting, appearance.framing, plaque, png));
        }

        private void write(FriendlyByteBuf buffer) {
            buffer.writeUUID(requestId);
            buffer.writeUUID(edit.editId);
            buffer.writeEnum(edit.hand);
            buffer.writeByte(edit.slot);
            buffer.writeUUID(edit.imageId);
            buffer.writeShort(edit.width);
            buffer.writeShort(edit.height);
            buffer.writeUtf(edit.title, PaintingItem.MAX_TITLE_LENGTH);
            new Appearance(edit.lighting, edit.framing).write(buffer);
            edit.plaque.write(buffer);
            buffer.writeByteArray(edit.png);
        }
    }

    private record PaintResult(UUID attempt, boolean accepted, Component message) {
        private static PaintResult read(FriendlyByteBuf buffer) {
            return new PaintResult(buffer.readUUID(), buffer.readBoolean(), buffer.readComponent());
        }

        private void write(FriendlyByteBuf buffer) {
            buffer.writeUUID(attempt);
            buffer.writeBoolean(accepted);
            buffer.writeComponent(message);
        }
    }

    private record ImageRequest(int entityId, UUID imageId) {
        private static ImageRequest read(FriendlyByteBuf buffer) {
            return new ImageRequest(buffer.readVarInt(), buffer.readUUID());
        }

        private void write(FriendlyByteBuf buffer) {
            buffer.writeVarInt(entityId);
            buffer.writeUUID(imageId);
        }
    }

    private record ItemImageRequest(UUID imageId) {
        private static ItemImageRequest read(FriendlyByteBuf buffer) {
            return new ItemImageRequest(buffer.readUUID());
        }

        private void write(FriendlyByteBuf buffer) {
            buffer.writeUUID(imageId);
        }
    }

    private record AlbumTakeRequest(InteractionHand hand, int slot, UUID revision, int index) {
        private static AlbumTakeRequest read(FriendlyByteBuf buffer) {
            return new AlbumTakeRequest(buffer.readEnum(InteractionHand.class), buffer.readVarInt(),
                    buffer.readUUID(), buffer.readVarInt());
        }

        private void write(FriendlyByteBuf buffer) {
            buffer.writeEnum(hand);
            buffer.writeVarInt(slot);
            buffer.writeUUID(revision);
            buffer.writeVarInt(index);
        }
    }

    private record AlbumMoveRequest(InteractionHand hand, int slot, UUID revision, int from, int to, UUID requestId) {
        private static AlbumMoveRequest read(FriendlyByteBuf buffer) {
            return new AlbumMoveRequest(buffer.readEnum(InteractionHand.class), buffer.readVarInt(), buffer.readUUID(),
                    buffer.readVarInt(), buffer.readVarInt(), buffer.readUUID());
        }

        private void write(FriendlyByteBuf buffer) {
            buffer.writeEnum(hand);
            buffer.writeVarInt(slot);
            buffer.writeUUID(revision);
            buffer.writeVarInt(from);
            buffer.writeVarInt(to);
            buffer.writeUUID(requestId);
        }
    }

    private record AlbumMoveResult(UUID requestId, boolean accepted) {
        private static AlbumMoveResult read(FriendlyByteBuf buffer) {
            return new AlbumMoveResult(buffer.readUUID(), buffer.readBoolean());
        }

        private void write(FriendlyByteBuf buffer) {
            buffer.writeUUID(requestId);
            buffer.writeBoolean(accepted);
        }
    }

    private record Appearance(PaintingLighting lighting, PaintingFraming framing) {
        private static final Appearance DEFAULT = new Appearance(PaintingLighting.NORMAL, PaintingFraming.NONE);

        private static Appearance read(FriendlyByteBuf buffer) {
            return new Appearance(PaintingLighting.unpack(buffer.readUnsignedShort()),
                    PaintingFraming.unpack(buffer.readUnsignedByte()));
        }

        private void write(FriendlyByteBuf buffer) {
            buffer.writeShort(lighting.packed());
            buffer.writeByte(framing.packed());
        }
    }

    public record DisplaySettings(PaintingLighting lighting, PaintingFraming framing, PaintingOffset offset,
                                  PaintingPlaque plaque) {
        private static DisplaySettings of(CustomPainting painting) {
            return new DisplaySettings(painting.lighting(), painting.framing(), painting.offset(), painting.plaque());
        }

        private static DisplaySettings read(FriendlyByteBuf buffer) {
            Appearance appearance = Appearance.read(buffer);
            return new DisplaySettings(appearance.lighting, appearance.framing,
                    PaintingOffset.read(buffer), PaintingPlaque.read(buffer));
        }

        private void write(FriendlyByteBuf buffer) {
            new Appearance(lighting, framing).write(buffer);
            offset.write(buffer);
            plaque.write(buffer);
        }
    }

    private record AppearanceOpened(int entityId, UUID paintingId, UUID editId, DisplaySettings settings) {
        private static AppearanceOpened read(FriendlyByteBuf buffer) {
            return new AppearanceOpened(buffer.readVarInt(), buffer.readUUID(), buffer.readUUID(), DisplaySettings.read(buffer));
        }

        private void write(FriendlyByteBuf buffer) {
            buffer.writeVarInt(entityId);
            buffer.writeUUID(paintingId);
            buffer.writeUUID(editId);
            settings.write(buffer);
        }
    }

    private record AppearanceUpdate(UUID editId, UUID requestId, DisplaySettings settings) {
        private static AppearanceUpdate read(FriendlyByteBuf buffer) {
            return new AppearanceUpdate(buffer.readUUID(), buffer.readUUID(), DisplaySettings.read(buffer));
        }

        private void write(FriendlyByteBuf buffer) {
            buffer.writeUUID(editId);
            buffer.writeUUID(requestId);
            settings.write(buffer);
        }
    }

    public enum AppearanceStatus {
        SAVED, BLOCKED, EXPIRED
    }

    private record AppearanceResult(UUID requestId, AppearanceStatus status) {
        private static AppearanceResult read(FriendlyByteBuf buffer) {
            return new AppearanceResult(buffer.readUUID(), buffer.readEnum(AppearanceStatus.class));
        }

        private void write(FriendlyByteBuf buffer) {
            buffer.writeUUID(requestId);
            buffer.writeEnum(status);
        }
    }

    private record ImageResponse(UUID imageId, byte[] png) {
        private static ImageResponse read(FriendlyByteBuf buffer) {
            return new ImageResponse(buffer.readUUID(), buffer.readByteArray(PaintingFormat.MAX_IMAGE_BYTES));
        }

        private void write(FriendlyByteBuf buffer) {
            buffer.writeUUID(imageId);
            buffer.writeByteArray(png);
        }
    }
}
