package io.github.dyegotkrd.vaporescama.vapor;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;

class GerenciadorRedesTest {
    private static final HolderLookup.Provider SEM_REGISTROS = null; // save/carregar não consultam registros

    @Test
    void vaporMexidoDepoisDePorSobreviveASalvarECarregar() {
        GerenciadorRedes g = new GerenciadorRedes();
        BlockPos a = new BlockPos(0, 64, 0);
        BlockPos b = a.east();
        g.colocar(a, 1);
        g.colocar(b, 3);
        g.rede(a).adicionar(12); // mexido depois do último colocar, como faz a caldeira a cada tick

        GerenciadorRedes lido = GerenciadorRedes.carregar(g.save(new CompoundTag(), SEM_REGISTROS), SEM_REGISTROS);

        assertSame(lido.rede(a), lido.rede(b));
        assertEquals(12, lido.rede(a).vapor(), 1e-9);
        assertEquals(4, lido.rede(a).volume(), 1e-9);
    }

    @Test
    void redesSeparadasContinuamSeparadas() {
        GerenciadorRedes g = new GerenciadorRedes();
        BlockPos a = new BlockPos(0, 64, 0);
        BlockPos c = a.east(2);
        g.colocar(a, 1);
        g.colocar(c, 1);
        GerenciadorRedes lido = GerenciadorRedes.carregar(g.save(new CompoundTag(), SEM_REGISTROS), SEM_REGISTROS);
        assertNotSame(lido.rede(a), lido.rede(c));
    }
}
