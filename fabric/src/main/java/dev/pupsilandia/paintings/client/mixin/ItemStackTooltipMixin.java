package dev.pupsilandia.paintings.client.mixin;

import dev.pupsilandia.paintings.client.PaintingTooltips;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemStack.class)
abstract class ItemStackTooltipMixin {
    @Inject(method = "getTooltipImage", at = @At("RETURN"), cancellable = true)
    private void pupsipaintings$addPaintingPreview(CallbackInfoReturnable<Optional<TooltipComponent>> info) {
        if (info.getReturnValue().isPresent()) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        if (client == null) {
            return;
        }
        var window = client.getWindow();
        var preview = PaintingTooltips.createPreview((ItemStack) (Object) this,
                window.getGuiScaledWidth(), window.getGuiScaledHeight());
        if (preview != null) {
            info.setReturnValue(Optional.of(preview));
        }
    }
}
