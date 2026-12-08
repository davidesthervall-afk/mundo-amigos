package cr.mundoamigos.mundobros;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

/**
 * Mundo Bros: la guía del servidor (libro de Modonomicon) y la bienvenida a los jugadores nuevos.
 * Lo que es solo de pantalla (tecla H y botones) está en MundoBrosCliente.
 * NeoForge exige que esta clase tenga un solo constructor público.
 */
@Mod(MundoBros.ID)
public final class MundoBros {
    public static final String ID = "mundobros";
    /** Lo llena MundoBrosCliente; en el servidor no hace nada. */
    public static Runnable abrirGuia = () -> { };

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    public static final DeferredItem<Item> GUIA = ITEMS.register("guia", () -> new Guia(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));

    public MundoBros(IEventBus busDelMod) {
        ITEMS.register(busDelMod);
        busDelMod.addListener(BuildCreativeModeTabContentsEvent.class, e -> {
            if (e.getTabKey().location().getPath().equals("tools_and_utilities")) e.accept(GUIA.get());
        });
        // Crafteo exacto: mensajes, el trabajo de cada tick y limpiar al salir
        busDelMod.addListener(net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent.class, cr.mundoamigos.mundobros.crafteo.Red::registrar);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.tick.ServerTickEvent.Post.class,
            e -> cr.mundoamigos.mundobros.crafteo.Trabajo.tickTodos());
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent.class, e -> {
            if (e.getEntity() instanceof net.minecraft.server.level.ServerPlayer j) cr.mundoamigos.mundobros.crafteo.Trabajo.salio(j);
        });
    }

    static final class Guia extends Item {
        Guia(Properties p) { super(p); }

        @Override
        public InteractionResultHolder<ItemStack> use(Level nivel, Player jugador, InteractionHand mano) {
            if (nivel.isClientSide) abrirGuia.run();
            return InteractionResultHolder.sidedSuccess(jugador.getItemInHand(mano), nivel.isClientSide);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lineas, TooltipFlag flag) {
            lineas.add(Component.translatable("book.mundobros.guia.book.tooltip").withStyle(net.minecraft.ChatFormatting.GRAY));
        }
    }
}
