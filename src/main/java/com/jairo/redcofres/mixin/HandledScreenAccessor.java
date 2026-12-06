package com.jairo.redcofres.mixin;

import net.minecraft.client.gui.screen.ingame.HandledScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Permite leer la posición en pantalla de la ventana del cofre. */
@Mixin(HandledScreen.class)
public interface HandledScreenAccessor {
    @Accessor("x")
    int redcofres$getX();

    @Accessor("y")
    int redcofres$getY();

    @Accessor("backgroundWidth")
    int redcofres$getAncho();

    @Accessor("backgroundHeight")
    int redcofres$getAlto();
}
