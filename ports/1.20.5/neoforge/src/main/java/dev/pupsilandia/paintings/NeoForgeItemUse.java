package dev.pupsilandia.paintings;

import java.lang.reflect.Method;
import java.util.Arrays;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

final class NeoForgeItemUse {
    private static final Gate GATE = resolveGate();

    private NeoForgeItemUse() {
    }

    static boolean permits(PlayerInteractEvent.RightClickBlock event) {
        try {
            Object result = GATE.getter().invoke(event);
            return result != null && result != GATE.denied();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Unable to read NeoForge's item-use decision", e);
        }
    }

    private static Gate resolveGate() {
        try {
            // NeoForge 20.6 changed this getter's return type. Resolve it once so both runtimes honor vetoes.
            Method getter = PlayerInteractEvent.RightClickBlock.class.getMethod("getUseItem");
            Class<?> resultType = getter.getReturnType();
            String deniedName = switch (resultType.getName()) {
                case "net.neoforged.bus.api.Event$Result" -> "DENY";
                case "net.neoforged.neoforge.common.util.TriState" -> "FALSE";
                default -> throw new IllegalStateException("Unsupported NeoForge item-use result type: " + resultType);
            };
            Object denied = Arrays.stream(resultType.getEnumConstants())
                    .filter(value -> ((Enum<?>) value).name().equals(deniedName))
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException("Missing NeoForge item-use denial value: " + deniedName));
            return new Gate(getter, denied);
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException("Missing NeoForge item-use decision getter", e);
        }
    }

    private record Gate(Method getter, Object denied) {
    }
}
