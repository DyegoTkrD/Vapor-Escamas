package io.github.dyegotkrd.vaporescama.covil;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.combate.DadosChefe;
import io.github.dyegotkrd.vaporescama.entidade.Caldrax;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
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
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureCheckResult;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Bússola de vapor (PLAN-0014; como a de meteorito do Applied Energistics): aponta para o covil ainda não visitado
 * mais perto, entre os covis possíveis do {@code random_spread} (conta pura, como o /locate) confirmados pelo
 * StructureManager. Busca no servidor a cada {@code bussola_intervalo} ticks com o item no inventário, e no uso; o alvo
 * vai no componente {@code lodestone_tracker} e o cliente desenha o ponteiro como a bússola do jogo.
 */
public class BussolaItem extends Item {
    public static final ResourceKey<Structure> COVIL = ResourceKey.create(Registries.STRUCTURE,
            ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "covil_caldrax"));

    /** Chunks de início dos covis visitados (attachment registrado em MarcaGlandula, carregada no construtor do mod). */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<List<Long>>> VISITADOS =
            io.github.dyegotkrd.vaporescama.dissecacao.MarcaGlandula.COVIS_VISITADOS;

    public BussolaItem(Properties propriedades) {
        super(propriedades);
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

    @Override
    public void inventoryTick(ItemStack item, Level nivel, Entity dono, int compartimento, boolean naMao) {
        if (nivel instanceof ServerLevel servidor && dono instanceof Player jogador) {
            DadosChefe.de(Caldrax.ID).ifPresent(d -> {
                long intervalo = Math.max(1, (long) d.numero("bussola_intervalo"));
                if ((servidor.getGameTime() + jogador.getId()) % intervalo == 0) {
                    atualizar(servidor, item, jogador, d.numero("bussola_raio"));
                }
            });
        }
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level nivel, Player jogador, InteractionHand mao) {
        ItemStack item = jogador.getItemInHand(mao);
        if (nivel instanceof ServerLevel servidor) {
            DadosChefe.de(Caldrax.ID).ifPresent(d -> atualizar(servidor, item, jogador, d.numero("bussola_raio")));
        }
        return InteractionResultHolder.sidedSuccess(item, nivel.isClientSide());
    }

    /** Põe no item o covil não visitado mais perto, a até {@code raio} blocos; sem nenhum, tira o alvo (gira à toa). */
    public static void atualizar(ServerLevel nivel, ItemStack item, Player jogador, double raio) {
        Optional<BlockPos> alvo = buscar(nivel, jogador.blockPosition(), raio, new HashSet<>(jogador.getData(VISITADOS)));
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

    /** Centro (meio do chunk de início) do covil não visitado mais perto; fora do Overworld ou sem covil possível, nenhum. */
    public static Optional<BlockPos> buscar(ServerLevel nivel, BlockPos de, double raio, Set<Long> visitados) {
        if (nivel.dimension() != Level.OVERWORLD) {
            return Optional.empty();
        }
        var holder = nivel.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolder(COVIL);
        if (holder.isEmpty()) {
            return Optional.empty();
        }
        var estado = nivel.getChunkSource().getGeneratorState();
        for (var colocacao : estado.getPlacementsForStructure(holder.get())) {
            if (!(colocacao instanceof RandomSpreadStructurePlacement espalhada)) {
                continue;
            }
            int espaco = espalhada.spacing(), cx = de.getX() >> 4, cz = de.getZ() >> 4;
            int celulas = (int) Math.ceil(raio / (espaco * 16.0)) + 1;
            List<BuscaCovil.Candidata> candidatas = new ArrayList<>();
            for (int gx = -celulas; gx <= celulas; gx++) {
                for (int gz = -celulas; gz <= celulas; gz++) {
                    ChunkPos c = espalhada.getPotentialStructureChunk(estado.getLevelSeed(), cx + gx * espaco, cz + gz * espaco);
                    if (espalhada.isStructureChunk(estado, c.x, c.z)) {
                        candidatas.add(new BuscaCovil.Candidata(c.x, c.z));
                    }
                }
            }
            // Da mais perto à mais longe: o StructureManager só confere até achar uma (bioma e cobertura, como o /locate).
            for (var c : BuscaCovil.ordenadas(de.getX(), de.getZ(), candidatas, visitados, raio)) {
                ChunkPos chunk = new ChunkPos(c.chunkX(), c.chunkZ());
                if (gera(nivel, holder.get().value(), espalhada, chunk)) {
                    return Optional.of(chunk.getMiddleBlockPosition(0));
                }
            }
        }
        return Optional.empty();
    }

    /** O mesmo teste do ChunkGenerator.getStructureGeneratingAt (sem pular os já conhecidos). */
    private static boolean gera(ServerLevel nivel, Structure estrutura, RandomSpreadStructurePlacement colocacao, ChunkPos chunk) {
        var gerenciador = nivel.structureManager();
        StructureCheckResult r = gerenciador.checkStructurePresence(chunk, estrutura, colocacao, false);
        if (r != StructureCheckResult.CHUNK_LOAD_NEEDED) {
            return r == StructureCheckResult.START_PRESENT;
        }
        var acesso = nivel.getChunk(chunk.x, chunk.z, ChunkStatus.STRUCTURE_STARTS);
        var inicio = gerenciador.getStartForStructure(SectionPos.bottomOf(acesso), estrutura, acesso);
        return inicio != null && inicio.isValid();
    }

    @Override
    public void appendHoverText(ItemStack item, TooltipContext contexto, List<Component> dica, TooltipFlag flag) {
        dica.add(Component.translatable("item.vaporescama.bussola_de_vapor.dica").withStyle(net.minecraft.ChatFormatting.GRAY));
    }
}
