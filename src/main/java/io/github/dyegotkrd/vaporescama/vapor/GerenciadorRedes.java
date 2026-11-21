package io.github.dyegotkrd.vaporescama.vapor;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.LongFunction;

/**
 * Redes de vapor de um nível. Bloco de vapor vizinho de bloco de vapor está ligado.
 * A rede só é refeita ao pôr ou tirar um bloco de vapor, nunca a cada tick (PLAN-0004, decisão "Modelo da rede").
 * Guarda o nome da máquina em cada posição, não o volume: o volume vem do dado atual e é recalculado, com o vapor
 * mantido, na primeira consulta depois de um /reload (PLAN-0005: nada do JSON é fixado ao pôr o bloco).
 */
public final class GerenciadorRedes extends SavedData {
    private static final String NOME = "vaporescama_redes";

    private final Map<Long, Integer> redeDe = new HashMap<>();
    private final Map<Long, String> maquinaDe = new HashMap<>();
    /** Só posições de mundo salvo antes do PLAN-0005, sem o nome: guardam o volume antigo até o bloco ser trocado. */
    private final Map<Long, Double> volumeAntigo = new HashMap<>();
    /** Versão de {@link DadosMaquinas} com que os volumes foram calculados; -1 obriga a calcular na primeira consulta. */
    private int versaoVista = -1;
    private final Map<Integer, RedeVapor> redes = new HashMap<>();
    private final Map<Integer, Set<Long>> membros = new HashMap<>();
    private int proximoId;

    public static GerenciadorRedes de(ServerLevel nivel) {
        return nivel.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(GerenciadorRedes::new, GerenciadorRedes::carregar, null), NOME);
    }

    public RedeVapor rede(BlockPos pos) {
        atualizarVolumes();
        Integer id = redeDe.get(pos.asLong());
        return id == null ? null : redes.get(id);
    }

    private double volume(long pos) {
        String maquina = maquinaDe.get(pos);
        if (maquina == null) {
            return volumeAntigo.getOrDefault(pos, 0.0);
        }
        // Sem dados carregados o volume é 0: a rede fica inerte e o erro já está no log (DadosMaquinas)
        return DadosMaquinas.de(maquina).map(DadosMaquinas.Maquina::volume).orElse(0.0);
    }

    private long ultimaNomeacao = Long.MIN_VALUE;

    /**
     * Mundo salvo antes do PLAN-0005: dá às posições sem nome o nome do bloco que está nelas, assim que o chunk
     * estiver carregado, e daí em diante o volume vem do dado atual (o /reload as alcança). {@code nomeNoMundo}
     * devolve o nome da máquina na posição, ou null se o chunk não está carregado. No máximo uma vez por tick.
     */
    public void nomearAntigas(long agora, LongFunction<String> nomeNoMundo) {
        if (volumeAntigo.isEmpty() || agora == ultimaNomeacao) {
            return;
        }
        ultimaNomeacao = agora;
        boolean nomeou = false;
        for (var it = volumeAntigo.keySet().iterator(); it.hasNext(); ) {
            long pos = it.next();
            String nome = nomeNoMundo.apply(pos);
            if (nome != null) {
                maquinaDe.put(pos, nome);
                it.remove();
                nomeou = true;
            }
        }
        if (nomeou) {
            versaoVista = -1;
            setDirty();
        }
    }

    /** Teto do tubo na posição; o que não é tubo (ou não tem dado) não limita (PLAN-0022). */
    private double teto(long pos) {
        String maquina = maquinaDe.get(pos);
        return maquina == null ? Double.POSITIVE_INFINITY
                : DadosMaquinas.de(maquina, DadosMaquinas.Tubo.class).map(DadosMaquinas.Tubo::teto).orElse(Double.POSITIVE_INFINITY);
    }

    /** O menor teto dos tubos: a rede tem uma pressão só, e o tubo mais fraco decide por todos. */
    private double teto(Set<Long> posicoes) {
        return posicoes.stream().mapToDouble(this::teto).min().orElse(Double.POSITIVE_INFINITY);
    }

    /** Depois de um /reload, cada rede ganha o volume e o teto do dado atual e mantém o vapor. */
    private void atualizarVolumes() {
        int versao = DadosMaquinas.versao();
        if (versao == versaoVista) {
            return;
        }
        versaoVista = versao;
        for (var e : redes.entrySet()) {
            Set<Long> m = membros.get(e.getKey());
            RedeVapor nova = e.getValue().comVolume(m.stream().mapToDouble(this::volume).sum());
            nova.definirTeto(teto(m));
            e.setValue(nova);
        }
    }

    /** Uma rede que passou do teto neste tick e os tubos de menor teto dela (onde vaza e o que estoura). */
    public record Excesso(RedeVapor.Teto resultado, List<BlockPos> tubosFracos) {}

    /** Ticks da janela que o manômetro com {@code ver_rede} mostra por segundo (PLAN-0038): leitura, não balanceamento. */
    public static final int JANELA_MEDICAO = 20;

    /**
     * Tick do teto de todas as redes (PLAN-0022): uma comparação por rede; só a que está acima percorre os membros
     * para achar os tubos fracos. Não mexe no mundo: quem chama solta o vapor e estoura o tubo, depois de o laço
     * acabar (estourar um tubo refaz as redes).
     */
    public List<Excesso> tickTetos() {
        atualizarVolumes();
        List<Excesso> saida = new ArrayList<>();
        for (var e : redes.entrySet()) {
            RedeVapor rede = e.getValue();
            rede.fecharTick(JANELA_MEDICAO);
            if (rede.pressao() <= rede.teto()) {
                rede.tickTeto(0, 1); // zera a conta
                continue;
            }
            List<BlockPos> fracos = new ArrayList<>();
            DadosMaquinas.Tubo dado = null;
            for (long p : membros.get(e.getKey())) {
                if (teto(p) == rede.teto()) {
                    fracos.add(BlockPos.of(p));
                    dado = DadosMaquinas.de(maquinaDe.get(p), DadosMaquinas.Tubo.class).orElseThrow();
                }
            }
            if (dado != null) {
                saida.add(new Excesso(rede.tickTeto(dado.vazamento(), dado.ticksEstouro()), fracos));
                setDirty();
            }
        }
        return saida;
    }

    public void colocar(BlockPos pos, String maquina) {
        atualizarVolumes();
        long chave = pos.asLong();
        if (redeDe.containsKey(chave)) {
            return;
        }
        Set<Integer> vizinhas = new HashSet<>();
        for (Direction d : Direction.values()) {
            Integer id = redeDe.get(pos.relative(d).asLong());
            if (id != null) {
                vizinhas.add(id);
            }
        }
        List<RedeVapor> juntar = new ArrayList<>();
        Set<Long> todos = new HashSet<>();
        for (int id : vizinhas) {
            juntar.add(redes.remove(id));
            todos.addAll(membros.remove(id));
        }
        maquinaDe.put(chave, maquina);
        juntar.add(new RedeVapor(volume(chave), 0));
        todos.add(chave);
        criar(RedeVapor.fundir(juntar), todos);
        setDirty();
    }

    /** O vapor do bloco removido escapa; o resto se reparte entre os pedaços que sobraram, pelo volume. */
    public void remover(BlockPos pos) {
        atualizarVolumes();
        long chave = pos.asLong();
        Integer id = redeDe.remove(chave);
        if (id == null) {
            return;
        }
        double volumeSaiu = volume(chave);
        maquinaDe.remove(chave);
        volumeAntigo.remove(chave);
        RedeVapor antiga = redes.remove(id);
        Set<Long> restantes = membros.remove(id);
        restantes.remove(chave);
        antiga.retirar(antiga.pressao() * volumeSaiu);
        List<Set<Long>> pedacos = componentes(restantes);
        List<Double> volumes = pedacos.stream().map(p -> p.stream().mapToDouble(this::volume).sum()).toList();
        List<RedeVapor> novas = antiga.dividir(volumes);
        for (int i = 0; i < pedacos.size(); i++) {
            criar(novas.get(i), pedacos.get(i));
        }
        setDirty();
    }

    private void criar(RedeVapor rede, Set<Long> posicoes) {
        rede.definirTeto(teto(posicoes));
        int id = proximoId++;
        redes.put(id, rede);
        membros.put(id, posicoes);
        for (long p : posicoes) {
            redeDe.put(p, id);
        }
    }

    private static List<Set<Long>> componentes(Set<Long> posicoes) {
        List<Set<Long>> saida = new ArrayList<>();
        Set<Long> vistos = new HashSet<>();
        for (long inicio : posicoes) {
            if (!vistos.add(inicio)) {
                continue;
            }
            Set<Long> pedaco = new HashSet<>();
            ArrayDeque<Long> fila = new ArrayDeque<>(List.of(inicio));
            while (!fila.isEmpty()) {
                long atual = fila.poll();
                pedaco.add(atual);
                for (Direction d : Direction.values()) {
                    long viz = BlockPos.of(atual).relative(d).asLong();
                    if (posicoes.contains(viz) && vistos.add(viz)) {
                        fila.add(viz);
                    }
                }
            }
            saida.add(pedaco);
        }
        return saida;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registros) {
        ListTag lista = new ListTag();
        for (var e : redes.entrySet()) {
            CompoundTag r = new CompoundTag();
            r.putDouble("vapor", e.getValue().vapor());
            List<Long> pos = new ArrayList<>(membros.get(e.getKey()));
            r.putLongArray("posicoes", pos);
            ListTag nomes = new ListTag();
            pos.forEach(p -> nomes.add(StringTag.valueOf(maquinaDe.getOrDefault(p, ""))));
            r.put("maquinas", nomes);
            // O volume vai junto só para as posições sem nome (mundo antigo); as outras recalculam ao abrir.
            r.put("volumes", doubles(pos.stream().map(this::volume).toList()));
            lista.add(r);
        }
        tag.put("redes", lista);
        return tag;
    }

    private static ListTag doubles(List<Double> valores) {
        ListTag t = new ListTag();
        valores.forEach(v -> t.add(net.minecraft.nbt.DoubleTag.valueOf(v)));
        return t;
    }

    static GerenciadorRedes carregar(CompoundTag tag, HolderLookup.Provider registros) {
        GerenciadorRedes g = new GerenciadorRedes();
        for (Tag t : tag.getList("redes", Tag.TAG_COMPOUND)) {
            CompoundTag r = (CompoundTag) t;
            long[] pos = r.getLongArray("posicoes");
            ListTag vols = r.getList("volumes", Tag.TAG_DOUBLE);
            ListTag nomes = r.getList("maquinas", Tag.TAG_STRING); // vazia em mundo salvo antes do PLAN-0005
            Set<Long> conjunto = new HashSet<>();
            double volume = 0;
            for (int i = 0; i < pos.length; i++) {
                String nome = i < nomes.size() ? nomes.getString(i) : "";
                if (nome.isEmpty()) {
                    g.volumeAntigo.put(pos[i], vols.getDouble(i));
                } else {
                    g.maquinaDe.put(pos[i], nome);
                }
                volume += vols.getDouble(i);
                conjunto.add(pos[i]);
            }
            g.criar(new RedeVapor(volume, r.getDouble("vapor")), conjunto);
        }
        return g;
    }
}
