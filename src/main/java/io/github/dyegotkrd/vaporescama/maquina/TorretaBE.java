package io.github.dyegotkrd.vaporescama.maquina;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.entidade.Chefe;
import io.github.dyegotkrd.vaporescama.entidade.Monstro;
import io.github.dyegotkrd.vaporescama.som.Sons;
import io.github.dyegotkrd.vaporescama.vapor.DadosMaquinas;
import io.github.dyegotkrd.vaporescama.vapor.FaixaTrabalho;
import io.github.dyegotkrd.vaporescama.vapor.RedeVapor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Torreta de rebites (PLAN-0040): a cada {@code intervalo}, o vivo hostil mais perto até {@code alcance}, com linha livre,
 * leva {@code dano} no corpo pela fonte {@code vaporescama:torreta}, que não tem entidade causadora: a parte ignora
 * (só jogador quebra), o drop e o XP não saem ({@code killed_by_player} falso) e o chefão não perde vida
 * ({@link Chefe#hurt}), só acumula tombo ({@link Chefe#prepararTombo}). Nunca chama {@code hurtParte}.
 * Trabalha só para dono com o perk {@code torretas}, e só as {@code torretas} mais antigas dele ({@link Torretas}).
 */
public class TorretaBE extends MaquinaBE<DadosMaquinas.Torreta> {
    public static final ResourceKey<DamageType> DANO = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "torreta"));
    /** Um registro por nível, em memória; o nível novo de outro servidor começa vazio (a chave é o próprio nível). */
    private static final Map<Level, Torretas> REGISTROS = new WeakHashMap<>();
    private static final ItemStackHandler SEM_ITENS = new ItemStackHandler(0);

    /** Tempo de jogo em que o dono a colocou: a ordem do limite por dono. */
    private long ordem;
    /** Ticks até a próxima busca de alvo: uma busca por intervalo, não por tick. */
    private int espera;
    private boolean registrada;

    public TorretaBE(BlockPos pos, BlockState estado) {
        super(Maquinas.TORRETA_BE.get(), pos, estado, DadosMaquinas.Torreta.class);
    }

    public static Torretas registro(Level nivel) {
        synchronized (REGISTROS) {
            return REGISTROS.computeIfAbsent(nivel, n -> new Torretas());
        }
    }

    @Override
    public MenuMaquina.Tipo tipoTela() {
        return MenuMaquina.Tipo.CONVERSOR; // sem tela: o bloco não abre nenhuma (TorretaBlock.useWithoutItem)
    }

    @Override
    public IItemHandler itensDaTela() {
        return SEM_ITENS;
    }

    @Override
    protected int numeroProprio(int indice) {
        return 0;
    }

    @Override
    public void definirDono(ServerPlayer jogador) {
        sairDoRegistro();
        ordem = jogador.level().getGameTime();
        super.definirDono(jogador);
        entrarNoRegistro();
        // O retorno na barra de ação (PLAN-0040): por que a torreta não trabalha
        int limite = (int) perk("torretas");
        if (limite < 1) {
            jogador.displayClientMessage(Component.translatable("vaporescama.torreta.sem_perk"), true);
        } else if (!ativa(limite)) {
            jogador.displayClientMessage(Component.translatable("vaporescama.torreta.limite", limite), true);
        }
    }

    /** Entre as {@code limite} mais antigas do dono (testes). */
    public boolean ativa(int limite) {
        return dono() != null && level != null && registro(level).ativa(dono(), worldPosition.asLong(), limite);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        entrarNoRegistro();
    }

    @Override
    public void setRemoved() {
        sairDoRegistro();
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        sairDoRegistro();
        super.onChunkUnloaded();
    }

    private void entrarNoRegistro() {
        if (level != null && !level.isClientSide() && dono() != null) {
            registro(level).entrar(dono(), worldPosition.asLong(), ordem);
            registrada = true;
        }
    }

    private void sairDoRegistro() {
        if (registrada && level != null && dono() != null) {
            registro(level).sair(dono(), worldPosition.asLong());
            registrada = false;
        }
    }

    @Override
    protected boolean trabalhar(Level nivel, BlockPos pos, DadosMaquinas.Torreta d, FaixaTrabalho.Estado situacao) {
        int limite = (int) perk("torretas");
        if (situacao == FaixaTrabalho.Estado.PARADA || limite < 1 || !ativa(limite)) {
            return false; // a espera não zera: a pressão oscilando na mínima atiraria a cada volta, sem o intervalo
        }
        if (--espera > 0) {
            return true;
        }
        espera = d.intervalo();
        double custo = d.consumoTiro() * (situacao == FaixaTrabalho.Estado.VAZANDO ? d.fatorVazamento() : 1);
        RedeVapor rede = BlocoVapor.mexer(nivel, pos);
        LivingEntity alvo = alvo(nivel, pos, d.alcance());
        if (alvo == null || rede == null || rede.vapor() < custo) {
            return true;
        }
        rede.retirar(custo);
        atirar(nivel, pos, alvo, d);
        return true;
    }

    /** O vivo hostil mais perto até {@code alcance}, com linha livre: monstro do mod ou {@code Enemy} do jogo; nunca jogador. */
    public static LivingEntity alvo(Level nivel, BlockPos pos, double alcance) {
        Vec3 centro = Vec3.atCenterOf(pos);
        LivingEntity melhor = null;
        double melhorDist = alcance * alcance;
        for (LivingEntity e : nivel.getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(alcance),
                e -> e.isAlive() && !(e instanceof Player) && (e instanceof Monstro || e instanceof Enemy))) {
            double dist = e.distanceToSqr(centro);
            if (dist <= melhorDist && livre(nivel, centro, e)) {
                melhor = e;
                melhorDist = dist;
            }
        }
        return melhor;
    }

    /** Linha do centro da torreta ao meio do alvo sem bloco no caminho (a saída começa fora do próprio bloco). */
    static boolean livre(Level nivel, Vec3 centro, LivingEntity alvo) {
        Vec3 fim = alvo.position().add(0, alvo.getBbHeight() / 2, 0);
        Vec3 inicio = centro.add(fim.subtract(centro).normalize().scale(0.9));
        return nivel.clip(new ClipContext(inicio, fim, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, alvo)).getType() == HitResult.Type.MISS;
    }

    private void atirar(Level nivel, BlockPos pos, LivingEntity alvo, DadosMaquinas.Torreta d) {
        if (alvo instanceof Chefe c) {
            c.prepararTombo(d.dano() * d.tombo());
        }
        alvo.hurt(new DamageSource(nivel.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DANO)), (float) d.dano());
        nivel.playSound(null, pos, Sons.TORRETA.get(), SoundSource.BLOCKS, 1f, 1f);
        if (nivel instanceof ServerLevel s) {
            Vec3 a = Vec3.atCenterOf(pos), b = alvo.position().add(0, alvo.getBbHeight() / 2, 0);
            for (int i = 1; i <= 6; i++) { // rastro do rebite (efeito, não regra)
                Vec3 p = a.lerp(b, i / 7.0);
                s.sendParticles(ParticleTypes.SMOKE, p.x, p.y, p.z, 1, 0, 0, 0, 0);
            }
            s.sendParticles(ParticleTypes.CRIT, b.x, b.y, b.z, 4, 0.1, 0.1, 0.1, 0.1);
        }
    }

    /**
     * Mob morto pela torreta não deixa nada (PLAN-0040, decisão 3): o {@code killed_by_player} só segura as loot tables
     * do mod; as do jogo base e de outros mods (carne podre, pólvora, equipamento) cairiam e a torreta viraria fazenda.
     */
    public static void aoDropar(net.neoforged.neoforge.event.entity.living.LivingDropsEvent e) {
        if (e.getSource().is(DANO)) {
            e.setCanceled(true);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registros) {
        super.saveAdditional(tag, registros);
        tag.putLong("ordem", ordem);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registros) {
        super.loadAdditional(tag, registros);
        ordem = tag.getLong("ordem");
    }
}
