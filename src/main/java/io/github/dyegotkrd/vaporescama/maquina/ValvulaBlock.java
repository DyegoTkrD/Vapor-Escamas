package io.github.dyegotkrd.vaporescama.maquina;

import io.github.dyegotkrd.vaporescama.som.Sons;
import io.github.dyegotkrd.vaporescama.vapor.DadosMaquinas;
import io.github.dyegotkrd.vaporescama.vapor.RedeVapor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

import java.util.Optional;

/**
 * Válvula de alívio: joga fora o vapor acima do limite, e apita. Desperdiça de propósito (GDD). O nome do dado vem do
 * construtor (PLAN-0022): a reforçada é a mesma válvula com outro limite no JSON.
 */
public class ValvulaBlock extends Block implements BlocoVapor {
    public static final BooleanProperty ABERTA = BlockStateProperties.OPEN;
    private final String maquina;

    public ValvulaBlock(String maquina, Properties propriedades) {
        super(propriedades);
        this.maquina = maquina;
        registerDefaultState(stateDefinition.any().setValue(ABERTA, false));
    }

    @Override
    public String maquina() {
        return maquina;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> construtor) {
        construtor.add(ABERTA);
    }

    @Override
    protected void onPlace(BlockState estado, Level nivel, BlockPos pos, BlockState antigo, boolean movido) {
        BlocoVapor.aoColocar(estado, nivel, pos, antigo);
        agendar(nivel, pos);
    }

    private Optional<DadosMaquinas.Valvula> dados() {
        return DadosMaquinas.de(maquina(), DadosMaquinas.Valvula.class);
    }

    /** Sem dados, tenta de novo a cada segundo: o erro está no log e o /reload conserta. */
    private void agendar(Level nivel, BlockPos pos) {
        nivel.scheduleTick(pos, this, dados().map(DadosMaquinas.Valvula::intervalo).orElse(20));
    }

    @Override
    protected void onRemove(BlockState estado, Level nivel, BlockPos pos, BlockState novo, boolean movido) {
        BlocoVapor.aoRemover(estado, nivel, pos, novo);
        super.onRemove(estado, nivel, pos, novo, movido);
    }

    @Override
    protected void tick(BlockState estado, ServerLevel nivel, BlockPos pos, RandomSource aleatorio) {
        RedeVapor.Leitura rede = BlocoVapor.ler(nivel, pos);
        var dados = dados();
        // Lê antes; só marca para salvar quando de fato alivia.
        boolean abriu = rede != null && dados.isPresent() && rede.pressao() > dados.get().limite()
                && BlocoVapor.mexer(nivel, pos).aliviarAcima(dados.get().limite()) > 0;
        if (abriu != estado.getValue(ABERTA)) {
            nivel.setBlock(pos, estado.setValue(ABERTA, abriu), Block.UPDATE_CLIENTS);
        }
        if (abriu && nivel.getGameTime() % Sons.APITO_VALVULA < dados.get().intervalo()) { // uma execução por janela
            nivel.playSound(null, pos, Sons.VALVULA.get(), SoundSource.BLOCKS, 1f, 1f);
        }
        agendar(nivel, pos);
    }

    @Override
    public void animateTick(BlockState estado, Level nivel, BlockPos pos, RandomSource aleatorio) {
        if (estado.getValue(ABERTA)) {
            for (int i = 0; i < 3; i++) {
                nivel.addParticle(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
                        (aleatorio.nextDouble() - 0.5) * 0.05, 0.12, (aleatorio.nextDouble() - 0.5) * 0.05);
            }
        }
    }
}
