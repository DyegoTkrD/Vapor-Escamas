package io.github.dyegotkrd.vaporescama.entidade;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Cadastro dos chefões: id (o do JSON, do covil e do comando) → tipo de entidade (PLAN-0024). Preenchido no construtor do
 * mod; o covil, a arena e o comando pedem o tipo daqui, em vez de citar um chefão.
 */
public final class Chefes {
    private Chefes() {}

    private static final Map<String, Supplier<? extends EntityType<? extends Chefe>>> TIPOS = new LinkedHashMap<>();

    public static void cadastrar(String id, Supplier<? extends EntityType<? extends Chefe>> tipo) {
        TIPOS.put(id, tipo);
    }

    /** Os ids cadastrados, na ordem do cadastro. */
    public static Set<String> ids() {
        return Collections.unmodifiableSet(TIPOS.keySet());
    }

    /** O tipo do chefão; nulo se o id não tem cadastro. */
    public static EntityType<? extends Chefe> tipo(String id) {
        var t = TIPOS.get(id);
        return t == null ? null : t.get();
    }

    /** Faz nascer o chefão {@code id} em {@code pos}; nulo se o id não tem cadastro ou o jogo recusou. */
    public static Chefe nascer(ServerLevel nivel, String id, BlockPos pos, MobSpawnType motivo) {
        var tipo = tipo(id);
        return tipo == null ? null : tipo.spawn(nivel, pos, motivo);
    }
}
