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

    public static final class Covil {
        public final BlockPos centro;
        public final String chefe;
        private RegraCovil.Estado estado = RegraCovil.Estado.VIVO;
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

    /** Registra um covil com o chefão vivo; se já existe no centro, nada muda (recarregar não registra de novo). */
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

    public void morreu(BlockPos centro, long tick) {
        de(centro).ifPresent(c -> {
            c.estado = RegraCovil.Estado.MORTO;
            c.tickMorte = tick;
            c.vivo = null;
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

    static RegistroCovis carregar(CompoundTag tag, HolderLookup.Provider registros) {
        RegistroCovis r = new RegistroCovis();
        for (Tag e : tag.getList("covis", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) e;
            Covil c = new Covil(BlockPos.of(t.getLong("centro")), t.getString("chefe"));
            c.estado = RegraCovil.Estado.valueOf(t.getString("estado"));
            c.tickMorte = t.getLong("tickMorte");
            c.nasceEm = t.getLong("nasceEm");
            c.vivo = t.hasUUID("vivo") ? t.getUUID("vivo") : null;
            r.covis.put(c.centro.asLong(), c);
        }
        return r;
    }
}
