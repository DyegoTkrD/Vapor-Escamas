package io.github.dyegotkrd.vaporescama.teste;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.energy.IEnergyStorage;

import java.util.HashMap;
import java.util.Map;

/**
 * Receptor de FE para os GameTests (PLAN-0005, decisão "Receptor de FE nos testes"): a magnetita do jogo base aceita
 * FE e guarda, por posição, quanto recebeu e por qual lado foi pedida. Registrado só quando
 * {@code neoforge.enabledGameTestNamespaces} contém o mod, o que o build.gradle liga só no runGameTestServer: no
 * runClient, no runServer e no jar distribuído a magnetita não aceita FE (TASK-0012).
 */
public final class ReceptorFeTeste {
    private ReceptorFeTeste() {}

    public static final net.minecraft.world.level.block.Block BLOCO = Blocks.LODESTONE;

    public record Recebido(int fe, Direction lado) {}

    /** Só a thread do servidor escreve e lê; limpo ao parar o servidor. */
    public static final Map<BlockPos, Recebido> RECEBIDO = new HashMap<>();

    public static boolean ligado() {
        String ns = System.getProperty("neoforge.enabledGameTestNamespaces", "");
        return java.util.Arrays.asList(ns.split(",")).contains(VaporEscama.MODID);
    }

    public static void registrar(RegisterCapabilitiesEvent event) {
        event.registerBlock(Capabilities.EnergyStorage.BLOCK, (nivel, pos, estado, be, lado) -> receptor(pos.immutable(), lado), BLOCO);
    }

    private static IEnergyStorage receptor(BlockPos pos, Direction lado) {
        return new IEnergyStorage() {
            public int receiveEnergy(int maximo, boolean simular) {
                if (!simular && maximo > 0) {
                    Recebido antes = RECEBIDO.get(pos);
                    RECEBIDO.put(pos, new Recebido((antes == null ? 0 : antes.fe()) + maximo, lado));
                }
                return maximo;
            }
            public int extractEnergy(int maximo, boolean simular) { return 0; }
            public int getEnergyStored() { return RECEBIDO.containsKey(pos) ? RECEBIDO.get(pos).fe() : 0; }
            public int getMaxEnergyStored() { return Integer.MAX_VALUE; }
            public boolean canExtract() { return false; }
            public boolean canReceive() { return true; }
        };
    }
}
