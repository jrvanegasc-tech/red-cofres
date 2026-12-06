package com.jairo.redcofres.cliente;

import com.jairo.redcofres.CelularItem;
import com.jairo.redcofres.RedCofres;
import net.minecraft.client.item.ModelPredicateProviderRegistry;
import com.jairo.redcofres.red.ResultadosPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.util.ActionResult;
import net.minecraft.client.MinecraftClient;

public class RedCofresCliente implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        CelularItem.abrirPantalla = () -> MinecraftClient.getInstance().setScreen(new CelularScreen());

        // Textura del celular según su nivel
        ModelPredicateProviderRegistry.register(RedCofres.CELULAR, RedCofres.id("nivel"),
                (stack, mundo, entidad, semilla) -> CelularItem.nivel(stack) / 10f);

        ClientPlayNetworking.registerGlobalReceiver(ResultadosPayload.ID, (payload, contexto) -> {
            DatosCliente.actualizar(payload);
            if (contexto.client().currentScreen instanceof CelularScreen pantalla) {
                pantalla.datosRecibidos();
            }
            PanelInventario.datosRecibidos(contexto.client());
        });

        ClientPlayNetworking.registerGlobalReceiver(com.jairo.redcofres.red.ListasPayload.ID, (payload, contexto) -> {
            DatosListas.actualizar(payload);
            if (contexto.client().currentScreen instanceof ListasScreen pantalla) pantalla.datosRecibidos();
        });
        ClientPlayNetworking.registerGlobalReceiver(com.jairo.redcofres.red.AbrirPcPayload.ID, (payload, contexto) ->
                contexto.client().setScreen(new ListasScreen(false, payload, true)));

        WorldRenderEvents.LAST.register(Resaltador::dibujar);

        // Recordar qué bloque abrió el jugador
        UseBlockCallback.EVENT.register((jugador, mundo, mano, golpe) -> {
            if (mundo.isClient) CasillaResaltada.ultimoBloque = golpe.getBlockPos().toImmutable();
            return ActionResult.PASS;
        });

        // Brillo en la casilla del ítem dentro del cofre marcado
        ScreenEvents.AFTER_INIT.register((cliente, pantalla, ancho, alto) -> {
            CasillaResaltada.alAbrir(pantalla);
            PanelInventario.alAbrir(cliente, pantalla);
            ScreenEvents.afterRender(pantalla).register((p, ctx, mx, my, delta) -> CasillaResaltada.dibujar(p, ctx));
        });
        ClientTickEvents.END_CLIENT_TICK.register(CasillaResaltada::tick);
    }
}
