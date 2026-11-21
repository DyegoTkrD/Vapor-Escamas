package io.github.dyegotkrd.vaporescama.equipamento;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.rpg.ProgressoJogador;
import io.github.dyegotkrd.vaporescama.som.Sons;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

import java.util.Optional;

/**
 * Arma de fogo (PLAN-0032): segurar o uso por {@code recarga} ticks carrega, gastando a munição só no fim; soltar antes,
 * esquivar ou levar dano cancela sem gastar. Com a arma carregada, o uso atira: um raio do olho até {@code alcance}, que
 * para no primeiro bloco sólido ou na primeira caixa (inclusive a de uma parte), decidido no servidor num tick só. Os
 * números estão no data map {@code vaporescama:arma_de_fogo} ({@link ArmaDeFogoTipo}).
 */
public class ArmaDeFogo extends Item {
    /** Dano do tiro: {@code data/vaporescama/damage_type/bala.json}, na tag {@code minecraft:is_projectile}. */
    public static final ResourceKey<DamageType> BALA = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "bala"));
    /** Fração de recarga grátis abaixo da qual o crédito ainda não fecha 1 (0,1 × 10 dá 0,999…). */
    private static final double EPSILON = 1e-9;

    public ArmaDeFogo(Properties propriedades) {
        super(propriedades);
    }

    public static boolean carregada(ItemStack arma) {
        Holder<Item> bala = arma.get(Componentes.CARREGADA.get());
        return bala != null && bala.value() != Items.AIR;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level nivel, Player p, InteractionHand mao) {
        ItemStack arma = p.getItemInHand(mao);
        Optional<ArmaDeFogoTipo> tipo = ArmaDeFogoTipo.de(arma);
        if (tipo.isEmpty()) {
            return InteractionResultHolder.fail(arma);
        }
        if (carregada(arma)) {
            if (p instanceof ServerPlayer sp) {
                atirar(sp, arma, tipo.get());
            }
            return InteractionResultHolder.sidedSuccess(arma, nivel.isClientSide());
        }
        if (municao(p, tipo.get()).isEmpty()) {
            return InteractionResultHolder.fail(arma);
        }
        p.startUsingItem(mao);
        if (!nivel.isClientSide()) {
            passoFirme(p, ProgressoJogador.perk(p, "passo_firme"));
        }
        return InteractionResultHolder.consume(arma);
    }

    private static final ResourceLocation PASSO_FIRME = ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "passo_firme");
    /** Quanto do passo o jogo deixa a quem segura o uso de um item (o cliente multiplica a entrada por 0,2): regra do jogo, não balanceamento. */
    private static final double PASSO_USANDO = 0.2;

    /**
     * {@code passo_firme} (PLAN-0038): devolve {@code fracao} da velocidade que a recarga tira. O jogo anda a 0,2 segurando o
     * uso; o modificador temporário de velocidade leva a 0,2 + 0,8 × fração, e sai quando a recarga acaba ou é cortada.
     */
    static void passoFirme(Player p, double fracao) {
        var atributo = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        if (atributo == null) {
            return;
        }
        atributo.removeModifier(PASSO_FIRME);
        if (fracao > 0) {
            atributo.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(PASSO_FIRME,
                    fracao * (1 - PASSO_USANDO) / PASSO_USANDO, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    /** Fim da recarga, completa ou cortada: o passo volta ao normal. */
    @Override
    public void onStopUsing(ItemStack arma, LivingEntity quem, int restante) {
        if (!quem.level().isClientSide() && quem instanceof Player p) {
            passoFirme(p, 0);
        }
    }

    /**
     * {@code recarga} × (1 − {@code recarga_arma}), pelo menos 1 tick; vezes 2 quando a recarga guarda as duas balas do
     * {@code segunda_carga} (revisão do PLAN-0038: o perk dá ritmo, dois tiros seguidos, e não tiro a mais por segundo).
     */
    @Override
    public int getUseDuration(ItemStack arma, LivingEntity quem) {
        double perk = quem instanceof Player p ? ProgressoJogador.perk(p, "recarga_arma") : 0;
        return ArmaDeFogoTipo.de(arma).map(t -> Math.max(1, (int) Math.round(t.recarga() * (1 - perk)))
                * (quem instanceof Player p && duasCargas(p, t) ? 2 : 1)).orElse(0);
    }

    /**
     * A recarga guarda duas balas: arma de {@code cargas} 2, o {@code segunda_carga} e munição para duas no inventário.
     * shortcut: o crédito do {@code economia_municao} não conta aqui; com munição para uma e o crédito, a segunda entra
     * no tempo de uma. Contar o crédito se isso pesar em jogo.
     */
    static boolean duasCargas(Player p, ArmaDeFogoTipo t) {
        return t.cargas() >= 2 && ProgressoJogador.perk(p, "segunda_carga") >= 1 && (p.hasInfiniteMaterials()
                || t.municoes().stream().anyMatch(m -> m.consome().stream().allMatch(h -> p.getInventory().countItem(h.value()) >= 2)));
    }

    @Override
    public UseAnim getUseAnimation(ItemStack arma) {
        return UseAnim.BOW;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack arma, Level nivel, LivingEntity quem) {
        if (!nivel.isClientSide() && quem instanceof Player p) {
            ArmaDeFogoTipo.de(arma).ifPresent(t -> carregar(p, arma, t));
        }
        return arma;
    }

    /** O primeiro jeito de carregar que o inventário cobre (criativo: o primeiro). */
    static Optional<ArmaDeFogoTipo.Municao> municao(Player p, ArmaDeFogoTipo t) {
        if (p.hasInfiniteMaterials()) {
            return Optional.of(t.municoes().get(0));
        }
        return t.municoes().stream().filter(m -> m.consome().stream().allMatch(h -> p.getInventory().countItem(h.value()) > 0)).findFirst();
    }

    /**
     * Fim da recarga: gasta a munição (ou o crédito de {@code economia_municao}) e guarda a bala na arma. Com o
     * {@code segunda_carga} (PLAN-0038) e arma de {@code cargas} 2, guarda também a segunda bala, se houver munição para ela.
     */
    static void carregar(Player p, ItemStack arma, ArmaDeFogoTipo t) {
        Optional<ArmaDeFogoTipo.Municao> m = pagar(p, arma, t);
        if (m.isEmpty()) {
            return; // a munição saiu do inventário no meio da recarga
        }
        arma.set(Componentes.CARREGADA.get(), m.get().consome().get(0));
        if (t.cargas() >= 2 && ProgressoJogador.perk(p, "segunda_carga") >= 1) {
            pagar(p, arma, t).ifPresent(s -> arma.set(Componentes.SEGUNDA_CARGA.get(), s.consome().get(0)));
        }
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), Sons.ARMA_RECARGA.get(), SoundSource.PLAYERS, 1f, 1f);
    }

    /** Gasta uma munição (ou o crédito de {@code economia_municao}); vazio se o inventário não a cobre. */
    private static Optional<ArmaDeFogoTipo.Municao> pagar(Player p, ItemStack arma, ArmaDeFogoTipo t) {
        Optional<ArmaDeFogoTipo.Municao> m = municao(p, t);
        if (m.isEmpty()) {
            return m;
        }
        if (!p.hasInfiniteMaterials()) {
            double perk = ProgressoJogador.perk(p, "economia_municao");
            double credito = arma.getOrDefault(Componentes.CREDITO_MUNICAO.get(), 0.0) + perk;
            boolean gratis = credito >= 1 - EPSILON;
            if (perk > 0) {
                arma.set(Componentes.CREDITO_MUNICAO.get(), gratis ? Math.max(0, credito - 1) : credito);
            }
            if (!gratis) {
                m.get().consome().forEach(h -> gastar(p, h.value()));
            }
        }
        return m;
    }

    private static void gastar(Player p, Item item) {
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (inv.getItem(i).is(item)) {
                inv.removeItem(i, 1);
                return;
            }
        }
    }

    /** O tiro: descarrega, aplica o {@code intervalo} ao tipo de arma e acerta o que o raio pegar primeiro. */
    public static void atirar(ServerPlayer p, ItemStack arma, ArmaDeFogoTipo t) {
        Item bala = arma.get(Componentes.CARREGADA.get()).value();
        arma.remove(Componentes.CARREGADA.get());
        var segunda = arma.remove(Componentes.SEGUNDA_CARGA.get()); // PLAN-0038: a segunda bala passa a ser a da vez
        if (segunda != null) {
            arma.set(Componentes.CARREGADA.get(), segunda);
        }
        p.getCooldowns().addCooldown(arma.getItem(), t.intervalo());
        ServerLevel nivel = p.serverLevel();
        Vec3 olho = p.getEyePosition(), fim = olho.add(p.getViewVector(1f).scale(t.alcance()));
        HitResult bloco = nivel.clip(new ClipContext(olho, fim, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (bloco.getType() != HitResult.Type.MISS) {
            fim = bloco.getLocation();
        }
        // Inclui as PartEntity: Level.getEntities do NeoForge devolve as partes; vence a caixa mais perto do olho.
        EntityHitResult acerto = ProjectileUtil.getEntityHitResult(p, olho, fim, new AABB(olho, fim).inflate(1),
                e -> !e.isSpectator() && e.isPickable(), olho.distanceToSqr(fim));
        if (acerto != null) {
            fim = acerto.getLocation();
            acerto.getEntity().hurt(fonte(p, arma), (float) t.municao(bala).dano());
        }
        rastro(nivel, olho, fim);
        nivel.playSound(null, p.getX(), p.getY(), p.getZ(), Sons.ARMA_TIRO.get(), SoundSource.PLAYERS, 2f, 1f);
    }

    /** Fumaça na boca da arma e faísca no fim, com o rastro entre eles: o servidor manda, todos veem igual. */
    private static void rastro(ServerLevel nivel, Vec3 olho, Vec3 fim) {
        Vec3 passo = fim.subtract(olho);
        int n = (int) passo.length();
        for (int i = 1; i <= n; i++) {
            Vec3 ponto = olho.add(passo.scale((double) i / Math.max(1, n)));
            nivel.sendParticles(ParticleTypes.SMOKE, ponto.x, ponto.y, ponto.z, 1, 0, 0, 0, 0);
        }
        nivel.sendParticles(ParticleTypes.CRIT, fim.x, fim.y, fim.z, 6, 0.1, 0.1, 0.1, 0.2);
    }

    /**
     * Fonte do tiro: leva a arma que atirou, para o corte, o tombo e os encantamentos saírem dela e não da mão principal
     * (revisão do PLAN-0032: lâmina com {@code incendiar} na principal e pistola na secundária acendia cada bala).
     */
    public static final class Fonte extends DamageSource {
        private final ItemStack arma;

        private Fonte(Player p, ItemStack arma) {
            super(p.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(BALA), p);
            this.arma = arma.copy();
        }

        @Override
        public ItemStack getWeaponItem() {
            return arma;
        }
    }

    public static DamageSource fonte(Player p, ItemStack arma) {
        return new Fonte(p, arma);
    }

    /** Fonte com a arma de fogo da mão (a principal primeiro), para os testes. */
    public static DamageSource fonte(Player p) {
        return fonte(p, ArmaDeFogoTipo.de(p.getMainHandItem()).isPresent() ? p.getMainHandItem() : p.getOffhandItem());
    }

    private static Optional<ArmaDeFogoTipo> tipoDoTiro(DamageSource fonte) {
        return fonte instanceof Fonte f ? ArmaDeFogoTipo.de(f.arma) : Optional.empty();
    }

    /** Ticks que a bala com {@code bala_marcada} marca o chefão: o {@code marca} da arma que atirou (PLAN-0038). */
    public static int marca(DamageSource fonte) {
        return tipoDoTiro(fonte).map(ArmaDeFogoTipo::marca).orElse(0);
    }

    /** Corte da bala: o da arma que atirou mais {@code bala_perfurante} de quem atirou. */
    public static int corte(DamageSource fonte) {
        int perk = fonte.getEntity() instanceof Player p ? (int) ProgressoJogador.perk(p, "bala_perfurante") : 0;
        return tipoDoTiro(fonte).map(ArmaDeFogoTipo::corte).orElse(0) + perk;
    }

    /** Fração do dano que a bala soma ao tombo: {@code tombo} da arma que atirou × (1 + {@code tombo_bala}). */
    public static double fatorTombo(DamageSource fonte) {
        double perk = fonte.getEntity() instanceof Player p ? ProgressoJogador.perk(p, "tombo_bala") : 0;
        return tipoDoTiro(fonte).map(ArmaDeFogoTipo::tombo).orElse(0.0) * (1 + perk);
    }

    /** Tiro de bala? Fonte {@code vaporescama:bala} (a flecha segue como projétil). */
    public static boolean ehBala(DamageSource fonte) {
        return fonte.is(BALA);
    }

    /** Levar dano no meio da recarga a cancela, sem gastar munição. */
    public static void aoReceberDano(LivingDamageEvent.Post event) {
        if (event.getNewDamage() > 0) {
            interromper(event.getEntity());
        }
    }

    /** Para a recarga de arma de fogo em curso (esquiva, dano). */
    public static void interromper(LivingEntity quem) {
        if (quem.isUsingItem() && quem.getUseItem().getItem() instanceof ArmaDeFogo) {
            quem.stopUsingItem();
        }
    }
}
