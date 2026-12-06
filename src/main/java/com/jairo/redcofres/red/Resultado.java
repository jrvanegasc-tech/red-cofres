package com.jairo.redcofres.red;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.item.ItemStack;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.util.math.BlockPos;

/**
 * Un tipo de ítem dentro de un contenedor concreto.
 * {@code dentro}: si el ítem está dentro de un shulker o bolsa, el nombre de ese shulker/bolsa; si no, "".
 */
public record Resultado(ItemStack item, int cantidad, BlockPos pos, String dimension, String bloque, String nombre, String dentro) {
    /** Para enviarlo por red. */
    public static final PacketCodec<RegistryByteBuf, Resultado> CODEC = PacketCodec.of(Resultado::escribir, Resultado::leer);

    /** Para guardarlo con el mundo (memoria de los PCs). */
    public static final Codec<Resultado> CODEC_GUARDADO = RecordCodecBuilder.create(i -> i.group(
            ItemStack.CODEC.fieldOf("item").forGetter(Resultado::item),
            Codec.INT.fieldOf("cantidad").forGetter(Resultado::cantidad),
            BlockPos.CODEC.fieldOf("pos").forGetter(Resultado::pos),
            Codec.STRING.fieldOf("dim").forGetter(Resultado::dimension),
            Codec.STRING.fieldOf("bloque").forGetter(Resultado::bloque),
            Codec.STRING.fieldOf("nombre").forGetter(Resultado::nombre),
            Codec.STRING.optionalFieldOf("dentro", "").forGetter(Resultado::dentro)
    ).apply(i, Resultado::new));

    private void escribir(RegistryByteBuf buf) {
        ItemStack.PACKET_CODEC.encode(buf, item);
        buf.writeVarInt(cantidad);
        buf.writeBlockPos(pos);
        buf.writeString(dimension);
        buf.writeString(bloque);
        buf.writeString(nombre);
        buf.writeString(dentro);
    }

    private static Resultado leer(RegistryByteBuf buf) {
        return new Resultado(ItemStack.PACKET_CODEC.decode(buf), buf.readVarInt(), buf.readBlockPos(),
                buf.readString(), buf.readString(), buf.readString(), buf.readString());
    }
}
