package io.github.dyegotkrd.vaporescama.covil;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.combate.DadosMonstro;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureCheckResult;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Bússola de vapor (PLAN-0014; como a de meteorito do Applied Energistics): aponta para o covil ainda não visitado
 * mais perto, entre os covis possíveis do {@code random_spread} (conta pura, como o /locate) confirmados pelo
 * StructureManager sem gerar chunk. A busca fica guardada por jogador ({@link BuscaCovil#refazer}); o item a lê a cada
 * {@code bussola_intervalo} ticks no inventário, e o uso refaz na hora, com recarga. O alvo vai no componente
 * {@code lodestone_tracker} e o cliente desenha o ponteiro como a bússola do jogo.
 *
 * <p>PLAN-0025: a mesma classe serve a toda bússola. Cada uma recebe a tag das estruturas que procura
 * ({@code tags/worldgen/structure/}) e o chefão de cujo JSON lê {@code bussola_raio}, {@code _intervalo} e
 * {@code _recarga}. A bússola de vapor procura o covil do Caldrax; a de pressão, a mina da aranha.
 */
public class BussolaItem extends Item {
    public static final TagKey<Structure> TAG_VAPOR = tag("bussola_de_vapor"), TAG_PRESSAO = tag("bussola_de_pressao");

    private static TagKey<Structure> tag(String nome) {
        return TagKey.create(Registries.STRUCTURE, ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, nome));
    }

    /** Chunks de início dos covis visitados (attachment registrado em MarcaGlandula, carregada no construtor do mod). */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<List<Long>>> VISITADOS =
            io.github.dyegotkrd.vaporescama.dissecacao.MarcaGlandula.COVIS_VISITADOS;

    private final TagKey<Structure> alvos;
    private final String chefe;

    public BussolaItem(Properties propriedades, TagKey<Structure> alvos, String chefe) {
        super(propriedades);
        this.alvos = alvos;
        this.chefe = chefe;
    }

    /** As estruturas que esta bússola procura. */
    public TagKey<Structure> alvos() {
        return alvos;
    }

    public static boolean visitou(Player jogador, BlockPos centroCovil) {
        return jogador.getData(VISITADOS).contains(new ChunkPos(centroCovil).toLong());
    }

    public static void marcarVisitado(Player jogador, BlockPos centroCovil) {
        long chave = new ChunkPos(centroCovil).toLong();
        List<Long> atual = jogador.getData(VISITADOS);
        if (!atual.contains(chave)) {
            List<Long> nova = new ArrayList<>(atual);
            nova.add(chave);
            jogador.setData(VISITADOS, List.copyOf(nova));
        }
    }

    /** A última busca de cada jogador (só no servidor, não salva; some com o jogador). */
    private record Busca(ResourceKey<Level> dimensao, BlockPos de, Optional<BlockPos> alvo, long feitaEm) {}

    /** Por bússola: a de vapor e a de pressão no mesmo inventário não dividem a busca. */
    private final Map<Player, Busca> buscas = new WeakHashMap<>();
    /** Buscas feitas desde que o servidor abriu (testes). */
    public static long buscasFeitas;

    @Override
    public void inventoryTick(ItemStack item, Level nivel, Entity dono, int compartimento, boolean naMao) {
        if (nivel instanceof ServerLevel servidor && dono instanceof Player jogador) {
            DadosMonstro.de(chefe).ifPresent(d -> {
                long intervalo = Math.max(1, (long) d.numero("bussola_intervalo"));
                if ((servidor.getGameTime() + jogador.getId()) % intervalo == 0) {
                    atualizar(servidor, item, jogador, d.numero("bussola_raio"), false);
                }
            });
        }
    }

    /** No uso, refaz a busca na hora; a recarga ({@code bussola_recarga}) impede usar como busca por tick. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level nivel, Player jogador, InteractionHand mao) {
        ItemStack item = jogador.getItemInHand(mao);
        if (nivel instanceof ServerLevel servidor) {
            DadosMonstro.de(chefe).ifPresent(d -> {
                atualizar(servidor, item, jogador, d.numero("bussola_raio"), true);
                jogador.getCooldowns().addCooldown(this, (int) d.numero("bussola_recarga"));
            });
        }
        return InteractionResultHolder.sidedSuccess(item, nivel.isClientSide());
    }

    /** Põe no item o covil não visitado mais perto, a até {@code raio} blocos; sem nenhum, tira o alvo (gira à toa). */
    public static void atualizar(ServerLevel nivel, ItemStack item, Player jogador, double raio, boolean refazer) {
        if (!(item.getItem() instanceof BussolaItem bussola)) {
            return;
        }
        Optional<BlockPos> alvo = bussola.alvo(nivel, jogador, raio, refazer);
        LodestoneTracker atual = item.get(DataComponents.LODESTONE_TRACKER);
        if (alvo.isPresent()) {
            var novo = new LodestoneTracker(Optional.of(GlobalPos.of(nivel.dimension(), alvo.get())), false);
            if (!novo.equals(atual)) {
                item.set(DataComponents.LODESTONE_TRACKER, novo);
            }
        } else if (atual != null) {
            item.remove(DataComponents.LODESTONE_TRACKER);
        }
    }

    /**
     * O alvo do jogador: a busca guardada enquanto vale ({@link BuscaCovil#refazer}); {@code refazer} (o uso) busca de
     * novo. No máximo uma busca por jogador por tick, com quantas bússolas ele tiver (PLAN-0014, rodada 1).
     */
    Optional<BlockPos> alvo(ServerLevel nivel, Player jogador, double raio, boolean refazer) {
        long agora = nivel.getGameTime();
        Busca b = buscas.get(jogador);
        boolean mesmaDimensao = b != null && b.dimensao() == nivel.dimension();
        if (mesmaDimensao && b.feitaEm() == agora) {
            return b.alvo();
        }
        if (!refazer && b != null && !BuscaCovil.refazer(agora, b.feitaEm(),
                Math.sqrt(b.de().distToLowCornerSqr(jogador.getX(), b.de().getY(), jogador.getZ())), mesmaDimensao,
                b.alvo().isPresent(), b.alvo().map(p -> visitou(jogador, p)).orElse(false))) {
            return b.alvo();
        }
        buscasFeitas++;
        Busca nova = new Busca(nivel.dimension(), jogador.blockPosition(),
                buscar(nivel, alvos, jogador.blockPosition(), raio, new HashSet<>(jogador.getData(VISITADOS))), agora);
        buscas.put(jogador, nova);
        return nova.alvo();
    }

    /**
     * Centro (meio do chunk de início) do covil não visitado mais perto, entre as estruturas da tag; fora do Overworld
     * ou sem covil possível, nenhum.
     */
    public static Optional<BlockPos> buscar(ServerLevel nivel, TagKey<Structure> alvos, BlockPos de, double raio, Set<Long> visitados) {
        if (nivel.dimension() != Level.OVERWORLD) {
            return Optional.empty();
        }
        var estado = nivel.getChunkSource().getGeneratorState();
        Optional<BlockPos> melhor = Optional.empty();
        for (var holder : nivel.registryAccess().registryOrThrow(Registries.STRUCTURE).getTagOrEmpty(alvos)) {
            for (var colocacao : estado.getPlacementsForStructure(holder)) {
                if (!(colocacao instanceof RandomSpreadStructurePlacement espalhada)) {
                    continue;
                }
                int espaco = espalhada.spacing(), cx = de.getX() >> 4, cz = de.getZ() >> 4;
                int celulas = (int) Math.ceil(raio / (espaco * 16.0)) + 1;
                List<BuscaCovil.Candidata> candidatas = new ArrayList<>();
                for (int gx = -celulas; gx <= celulas; gx++) {
                    for (int gz = -celulas; gz <= celulas; gz++) {
                        ChunkPos c = espalhada.getPotentialStructureChunk(estado.getLevelSeed(), cx + gx * espaco, cz + gz * espaco);
                        candidatas.add(new BuscaCovil.Candidata(c.x, c.z));
                    }
                }
                // Distância e visitado primeiro (conta pura); depois, da mais perto à mais longe, a frequência e a zona de
                // exclusão (isStructureChunk) e o StructureManager, só até achar uma.
                for (var c : BuscaCovil.ordenadas(de.getX(), de.getZ(), candidatas, visitados, raio)) {
                    ChunkPos chunk = new ChunkPos(c.chunkX(), c.chunkZ());
                    if (espalhada.isStructureChunk(estado, c.chunkX(), c.chunkZ()) && gera(nivel, holder.value(), espalhada, chunk)) {
                        BlockPos achado = chunk.getMiddleBlockPosition(0);
                        if (melhor.isEmpty() || achado.distToLowCornerSqr(de.getX(), 0, de.getZ()) < melhor.get().distToLowCornerSqr(de.getX(), 0, de.getZ())) {
                            melhor = Optional.of(achado);
                        }
                        break;
                    }
                }
            }
        }
        return melhor;
    }

    /**
     * O covil nasce nesse chunk, sem gerar chunk nenhum (PLAN-0014, rodada 1: a busca gerava chunk na thread principal).
     * O StructureManager responde com o chunk já gerado (na memória ou no disco) ou com a conta do ponto de geração
     * (bioma e cobertura, sem gerar); {@code CHUNK_LOAD_NEEDED} quer dizer que a conta diz que nasce, mas o chunk ainda
     * não existe. Conta como covil: a busca seguinte, com o chunk já gerado pela chegada do jogador, confirma ou descarta.
     */
    private static boolean gera(ServerLevel nivel, Structure estrutura, RandomSpreadStructurePlacement colocacao, ChunkPos chunk) {
        return nivel.structureManager().checkStructurePresence(chunk, estrutura, colocacao, false) != StructureCheckResult.START_NOT_PRESENT;
    }

    @Override
    public void appendHoverText(ItemStack item, TooltipContext contexto, List<Component> dica, TooltipFlag flag) {
        dica.add(Component.translatable(getDescriptionId() + ".dica").withStyle(net.minecraft.ChatFormatting.GRAY));
    }
}
