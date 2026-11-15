package io.github.dyegotkrd.vaporescama.maquina;

import io.github.dyegotkrd.vaporescama.vapor.DadosMaquinas;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;
import java.util.function.BiPredicate;

/**
 * Fornalha a vapor (PLAN-0006): funde as receitas de fundição do jogo base com vapor, {@code fator_velocidade}
 * vezes mais rápida, e solta a experiência da receita (a mesma da fornalha do jogo) como orbe ao terminar cada item.
 */
public class FornalhaBE extends MaquinaProcessoBE<DadosMaquinas.Fornalha> {
    /** A entrada só aceita item com receita de fundição (servidor e previsão do cliente, MenuMaquina). */
    public static final BiPredicate<Level, ItemStack> ENTRADA_ACEITA = FornalhaBE::temReceita;

    /** Fração de experiência ainda não solta; gravada para não se perder entre itens. */
    private float experiencia;

    public FornalhaBE(BlockPos pos, BlockState estado) {
        super(Maquinas.FORNALHA_BE.get(), pos, estado, DadosMaquinas.Fornalha.class, ENTRADA_ACEITA);
    }

    @Override
    public MenuMaquina.Tipo tipoTela() {
        return MenuMaquina.Tipo.FORNALHA;
    }

    public static boolean temReceita(Level nivel, ItemStack item) {
        return nivel != null && !item.isEmpty() && fundicao(nivel, item).isPresent();
    }

    /** Receita de fundição com resultado; receita de outro mod com resultado vazio não conta. */
    private static Optional<net.minecraft.world.item.crafting.SmeltingRecipe> fundicao(Level nivel, ItemStack item) {
        return nivel.getRecipeManager().getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(item), nivel)
                .map(h -> h.value()).filter(r -> !r.getResultItem(nivel.registryAccess()).isEmpty());
    }

    @Override
    protected Optional<Receita> receita(Level nivel, ItemStack entrada, DadosMaquinas.Fornalha d) {
        return fundicao(nivel, entrada).map(r -> new Receita(r.getResultItem(nivel.registryAccess()),
                (int) Math.max(1, Math.round(r.getCookingTime() / d.fatorVelocidade())), 0, r.getExperience()));
    }

    @Override
    protected void aoTerminar(Level nivel, BlockPos pos, Receita receita) {
        experiencia += receita.experiencia();
        int inteira = (int) experiencia;
        if (inteira > 0 && nivel instanceof ServerLevel servidor) {
            experiencia -= inteira;
            ExperienceOrb.award(servidor, Vec3.atCenterOf(pos).add(0, 0.6, 0), inteira);
        }
    }

    public float experienciaGuardada() {
        return experiencia;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registros) {
        super.saveAdditional(tag, registros);
        tag.putFloat("experiencia", experiencia);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registros) {
        super.loadAdditional(tag, registros);
        experiencia = tag.getFloat("experiencia");
    }
}
