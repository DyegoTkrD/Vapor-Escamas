package io.github.dyegotkrd.vaporescama.vapor;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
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

/**
 * Redes de vapor de um nível. Bloco de vapor vizinho de bloco de vapor está ligado.
 * A rede só é refeita ao pôr ou tirar um bloco de vapor, nunca a cada tick (PLAN-0004, decisão "Modelo da rede").
 */
public final class GerenciadorRedes extends SavedData {
    private static final String NOME = "vaporescama_redes";

    private final Map<Long, Integer> redeDe = new HashMap<>();
    private final Map<Long, Double> volumeDe = new HashMap<>();
    private final Map<Integer, RedeVapor> redes = new HashMap<>();
    private final Map<Integer, Set<Long>> membros = new HashMap<>();
    private int proximoId;

    public static GerenciadorRedes de(ServerLevel nivel) {
        return nivel.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(GerenciadorRedes::new, GerenciadorRedes::carregar, null), NOME);
    }

    public RedeVapor rede(BlockPos pos) {
        Integer id = redeDe.get(pos.asLong());
        return id == null ? null : redes.get(id);
    }

    public int quantasRedes() {
        return redes.size();
    }

    public void colocar(BlockPos pos, double volume) {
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
        juntar.add(new RedeVapor(volume, 0));
        todos.add(chave);
        volumeDe.put(chave, volume);
        criar(RedeVapor.fundir(juntar), todos);
        setDirty();
    }

    /** O vapor do bloco removido escapa; o resto se reparte entre os pedaços que sobraram, pelo volume. */
    public void remover(BlockPos pos) {
        long chave = pos.asLong();
        Integer id = redeDe.remove(chave);
        if (id == null) {
            return;
        }
        double volumeSaiu = volumeDe.remove(chave);
        RedeVapor antiga = redes.remove(id);
        Set<Long> restantes = membros.remove(id);
        restantes.remove(chave);
        antiga.retirar(antiga.pressao() * volumeSaiu);
        List<Set<Long>> pedacos = componentes(restantes);
        List<Double> volumes = pedacos.stream().map(p -> p.stream().mapToDouble(volumeDe::get).sum()).toList();
        RedeVapor sobra = new RedeVapor(antiga.volume() - volumeSaiu < 0 ? 0 : antiga.volume() - volumeSaiu, antiga.vapor());
        List<RedeVapor> novas = sobra.dividir(volumes);
        for (int i = 0; i < pedacos.size(); i++) {
            criar(novas.get(i), pedacos.get(i));
        }
        setDirty();
    }

    private void criar(RedeVapor rede, Set<Long> posicoes) {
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
            r.put("volumes", doubles(pos.stream().map(volumeDe::get).toList()));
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

    private static GerenciadorRedes carregar(CompoundTag tag, HolderLookup.Provider registros) {
        GerenciadorRedes g = new GerenciadorRedes();
        for (Tag t : tag.getList("redes", Tag.TAG_COMPOUND)) {
            CompoundTag r = (CompoundTag) t;
            long[] pos = r.getLongArray("posicoes");
            ListTag vols = r.getList("volumes", Tag.TAG_DOUBLE);
            Set<Long> conjunto = new HashSet<>();
            double volume = 0;
            for (int i = 0; i < pos.length; i++) {
                g.volumeDe.put(pos[i], vols.getDouble(i));
                volume += vols.getDouble(i);
                conjunto.add(pos[i]);
            }
            g.criar(new RedeVapor(volume, r.getDouble("vapor")), conjunto);
        }
        return g;
    }
}
