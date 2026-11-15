package io.github.dyegotkrd.vaporescama.covil;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Covis de uma dimensão (PLAN-0007, Fase 4a), salvos no mundo como as redes de vapor ({@code GerenciadorRedes}).
 * Cada covil: centro (onde o chefão nasce e para onde volta), chefão, estado, tick da morte, UUID do chefão vivo e,
 * se a isca o chamou, o tick em que ele nasce. O raio não é guardado: vem do JSON do chefão (muda no /reload).
 * Quem preenche: a arena de teste e, na Fase 6, o núcleo do covil gerado.
 */
public final class RegistroCovis extends SavedData {
    private static final String NOME = "vaporescama_covis";
    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();

    public static final class Covil {
        public final BlockPos centro;
        public final String chefe;
        /** Nasce morto há muito (tick 0): sem chefão ligado, o retorno sozinho o traz quando alguém chegar. */
        private RegraCovil.Estado estado = RegraCovil.Estado.MORTO;
        private long tickMorte;
        private UUID vivo;
        private long nasceEm;

        Covil(BlockPos centro, String chefe) {
            this.centro = centro;
            this.chefe = chefe;
        }

        public RegraCovil.Estado estado() { return estado; }
        public long tickMorte() { return tickMorte; }
        public UUID vivo() { return vivo; }
        public long nasceEm() { return nasceEm; }
    }

    private final Map<Long, Covil> covis = new HashMap<>();

    public static RegistroCovis de(ServerLevel nivel) {
        return nivel.getDataStorage().computeIfAbsent(new SavedData.Factory<>(RegistroCovis::new, RegistroCovis::carregar, null), NOME);
    }

    /** Registra um covil sem chefão (morto no tick 0); quem o faz nascer chama {@link #nasceu}. Se já existe, nada muda. */
    public Covil registrar(BlockPos centro, String chefe) {
        Covil c = covis.computeIfAbsent(centro.asLong(), k -> new Covil(centro.immutable(), chefe));
        setDirty();
        return c;
    }

    public Optional<Covil> de(BlockPos centro) {
        return Optional.ofNullable(covis.get(centro.asLong()));
    }

    public Collection<Covil> todos() {
        return List.copyOf(covis.values());
    }

    public void remover(BlockPos centro) {
        if (covis.remove(centro.asLong()) != null) {
            setDirty();
        }
    }

    /** O covil mais perto de {@code pos} entre os de raio que a contém ({@code raio} do chefão de cada um). */
    public Optional<Covil> covilEm(BlockPos pos, java.util.function.ToDoubleFunction<String> raioDoChefe) {
        Covil melhor = null;
        double menor = Double.MAX_VALUE;
        for (Covil c : covis.values()) {
            double d = c.centro.distSqr(pos), r = raioDoChefe.applyAsDouble(c.chefe);
            if (d <= r * r && d < menor) {
                melhor = c;
                menor = d;
            }
        }
        return Optional.ofNullable(melhor);
    }

    public void nasceu(BlockPos centro, UUID chefao) {
        de(centro).ifPresent(c -> {
            c.estado = RegraCovil.Estado.VIVO;
            c.vivo = chefao;
            setDirty();
        });
    }

    /**
     * O chefão {@code chefao} morreu ou saiu do mundo: só conta se ele é o vivo do covil (um Caldrax antigo removido
     * não derruba o atual) e o covil está vivo (a morte e a remoção chamam as duas; vale a primeira).
     */
    public void morreu(BlockPos centro, long tick, UUID chefao) {
        de(centro).filter(c -> c.estado == RegraCovil.Estado.VIVO && (c.vivo == null || c.vivo.equals(chefao)))
                .ifPresent(c -> morreu(centro, tick));
    }

    /** Marca morto sem conferir quem (arena e testes). */
    public void morreu(BlockPos centro, long tick) {
        de(centro).ifPresent(c -> {
            c.estado = RegraCovil.Estado.MORTO;
            c.tickMorte = tick;
            c.vivo = null;
            setDirty();
        });
    }

    /** O chamado pela isca não nasceu (o jogo recusou): volta a morto, com o tick da morte de antes. */
    public void naoNasceu(BlockPos centro) {
        de(centro).filter(c -> c.estado == RegraCovil.Estado.CHAMADO).ifPresent(c -> {
            c.estado = RegraCovil.Estado.MORTO;
            setDirty();
        });
    }

    /** A isca chamou o chefão: nasce no tick dado. */
    public void chamar(BlockPos centro, long nasceEm) {
        de(centro).ifPresent(c -> {
            c.estado = RegraCovil.Estado.CHAMADO;
            c.nasceEm = nasceEm;
            setDirty();
        });
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registros) {
        ListTag lista = new ListTag();
        for (Covil c : covis.values()) {
            CompoundTag t = new CompoundTag();
            t.putLong("centro", c.centro.asLong());
            t.putString("chefe", c.chefe);
            t.putString("estado", c.estado.name());
            t.putLong("tickMorte", c.tickMorte);
            t.putLong("nasceEm", c.nasceEm);
            if (c.vivo != null) {
                t.putUUID("vivo", c.vivo);
            }
            lista.add(t);
        }
        tag.put("covis", lista);
        return tag;
    }

    /** Estado gravado; desconhecido (mundo de outra versão, arquivo mexido): morto no tick 0, com log, sem derrubar os outros. */
    private static RegraCovil.Estado estado(String nome, Covil c) {
        try {
            return RegraCovil.Estado.valueOf(nome);
        } catch (IllegalArgumentException e) {
            LOGGER.error("Vapor & Escama: covil em {} com estado desconhecido '{}'; volta como morto", c.centro.toShortString(), nome);
            return RegraCovil.Estado.MORTO; // tickMorte lido do NBT é sobrescrito abaixo
        }
    }

    static RegistroCovis carregar(CompoundTag tag, HolderLookup.Provider registros) {
        RegistroCovis r = new RegistroCovis();
        for (Tag e : tag.getList("covis", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) e;
            Covil c = new Covil(BlockPos.of(t.getLong("centro")), t.getString("chefe"));
            c.estado = estado(t.getString("estado"), c);
            c.tickMorte = c.estado.name().equals(t.getString("estado")) ? t.getLong("tickMorte") : 0;
            c.nasceEm = t.getLong("nasceEm");
            c.vivo = t.hasUUID("vivo") ? t.getUUID("vivo") : null;
            r.covis.put(c.centro.asLong(), c);
        }
        return r;
    }
}
