package cr.mundoamigos.mundobros.mixin;

import cr.mundoamigos.mundobros.Colocar;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * El servidor rechazaba los clics de Litematica por "muy lejos del bloque".
 * Solo deja pasar los que traen el valor escondido en X; los demás se revisan igual que siempre.
 */
@Mixin(value = ServerGamePacketListenerImpl.class, remap = false)
public abstract class ColocarPaqueteMixin {
    @Redirect(method = "handleUseItemOn", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/phys/Vec3;subtract(Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 mundobros$litematica(Vec3 clic, Vec3 centro) {
        Vec3 dif = clic.subtract(centro);
        return Colocar.codificado(dif.x + 0.5) ? new Vec3(0, dif.y, dif.z) : dif;
    }
}
