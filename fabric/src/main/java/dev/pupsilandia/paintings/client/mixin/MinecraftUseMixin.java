package dev.pupsilandia.paintings.client.mixin;

import dev.pupsilandia.paintings.client.AttachedPlaqueReading;
import net.minecraft.client.Minecraft;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class MinecraftUseMixin {
    @Inject(method = "startUseItem", at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/Minecraft;hitResult:Lnet/minecraft/world/phys/HitResult;",
            opcode = Opcodes.GETFIELD, ordinal = 0), cancellable = true)
    private void pupsipaintings$readAttachedPlaque(CallbackInfo info) {
        // A plaque can extend outside an entity hitbox, and players can read it with an empty hand.
        // Handle it before vanilla routes Use to an entity, block, or item.
        if (AttachedPlaqueReading.consumeUse((Minecraft) (Object) this)) {
            info.cancel();
        }
    }
}
