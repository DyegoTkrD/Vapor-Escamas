package io.github.dyegotkrd.vaporescama.entidade;

import io.github.dyegotkrd.vaporescama.combate.DadosMonstro;
import io.github.dyegotkrd.vaporescama.combate.Golpe;
import io.github.dyegotkrd.vaporescama.combate.MaquinaEstadosChefe;
import io.github.dyegotkrd.vaporescama.combate.Parte;
import io.github.dyegotkrd.vaporescama.combate.RegistroAtaque;
import io.github.dyegotkrd.vaporescama.combate.Regras;
import io.github.dyegotkrd.vaporescama.combate.Vetor;
import io.github.dyegotkrd.vaporescama.equipamento.Equipamento;
import io.github.dyegotkrd.vaporescama.som.Sons;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.entity.PartEntity;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.Animation;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Base de todo monstro com telegraph (PLAN-0010; Arquitetura, invariante 8: saiu do Caldrax no segundo monstro). O
 * servidor decide por tempo e forma ({@link MaquinaEstadosChefe}); a animação só acompanha (invariante 1). Os números
 * vêm de {@code data/vaporescama/monstro/<id>.json} ({@link DadosMonstro}).
 *
 * <p>Aqui fica o que o Caldrax e os mobs usam os dois: o laço da máquina de estados, o golpe por forma, o golpe que
 * a parte recebe (só jogador quebra, ricochete, estágio sincronizado) e o controlador GeckoLib. O padrão é o de mob do
 * jogo base (alvo pelo {@code targetSelector}, some longe, sem teto de dano); o Caldrax sobrescreve o que é de chefão.
 */
public abstract class Monstro extends PathfinderMob implements GeoEntity {
    public static final String CONTROLADOR = "principal";
    /** Estágio sincronizado que marca parte quebrada (o renderizador troca a parte pelo toco). */
    public static final int QUEBRADA = 99;

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    protected final MaquinaEstadosChefe maquina = new MaquinaEstadosChefe();
    protected final Map<String, Parte> partes = new HashMap<>();
    protected final Deque<String> ultimos = new ArrayDeque<>();
    protected final Set<UUID> atingidos = new HashSet<>();
    protected final Random acaso = new Random();
    protected int pausa;
    protected float yawGolpe;
    /** Vida das partes lida do NBT, aplicada quando os dados chegam. */
    protected CompoundTag partesSalvas;
    /**
     * Fração da vida máxima que cada jogador tirou de cada parte ainda inteira, medida no golpe (a parte reescala no meio
     * da luta quando o grupo muda), para repartir o XP da quebra (PLAN-0017); vai no NBT.
     */
    protected final Map<String, Map<UUID, Double>> danoPartes = new HashMap<>();
    private ParteMonstro[] partesEntidade = new ParteMonstro[0];
    private int proximoCaminho;
    private int caminhos;
    /** Drone-chamariz (PLAN-0040): distraído, no ocioso o monstro olha e anda até {@link #pontoDistracao} e não ataca. */
    private final io.github.dyegotkrd.vaporescama.combate.Distracao distracao = new io.github.dyegotkrd.vaporescama.combate.Distracao();
    private net.minecraft.world.phys.Vec3 pontoDistracao;

    protected Monstro(EntityType<? extends Monstro> tipo, Level nivel) {
        super(tipo, nivel);
    }

    /** Nome do arquivo em {@code monstro/}, do modelo e das animações. */
    public abstract String id();

    /** Toda animação além do idle e do walk que a luta dispara (registrada no controlador). */
    public abstract List<String> disparaveis();

    /** {@code telegraph}/{@code attack}/{@code recover} de cada ataque, {@code break} de cada parte e {@code death}. */
    protected static List<String> animacoesDeLuta(List<String> ataques, List<String> partes) {
        List<String> nomes = new ArrayList<>();
        for (String a : ataques) {
            nomes.addAll(List.of("telegraph." + a, "attack." + a, "recover." + a));
        }
        partes.forEach(p -> nomes.add("break." + p));
        nomes.add("death");
        return List.copyOf(nomes);
    }

    /** O estágio sincronizado da parte; a criatura que tem parte declara um por parte. */
    protected EntityDataAccessor<Integer> estagioDe(String parte) {
        throw new IllegalArgumentException("sem parte: " + parte);
    }

    /** O efeito da parte quebrada que é da criatura (drop na hora, por exemplo). Animação e som já foram. */
    protected void aoQuebrar(ParteMonstro parte, DadosMonstro.Criatura d) {}

    /** Caixas das partes posicionadas pelo servidor por estado: ele não sabe a pose da animação. */
    protected void posicionarPartes() {}

    /** As caixas de acerto da criatura (no construtor). */
    protected void definirPartes(ParteMonstro... caixas) {
        partesEntidade = caixas;
        // Como o EnderDragon (MC-158205): o pai e as partes em ids seguidos, reservados no contador. Sem isso a parte
        // pega o id da próxima entidade, e servidor e cliente divergem na geração de mundo em paralelo.
        setId(ENTITY_COUNTER.getAndAdd(caixas.length + 1) + 1);
    }

    // ------------------------------------------------------------------ alvo e metas de mob

    /** Mob do jogo base: anda à toa e escolhe o jogador mais perto como alvo; a máquina de estados faz o resto. */
    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8f));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    /** O jogador a atacar: o alvo do {@code targetSelector}. O Caldrax escolhe pelo dano recente. */
    protected Player escolherAlvo(DadosMonstro.Criatura d) {
        return getTarget() instanceof Player p && p.isAlive() && !p.isSpectator() && !p.getAbilities().invulnerable ? p : null;
    }

    @Override
    public boolean shouldDespawnInPeaceful() {
        return true;
    }

    // ------------------------------------------------------------------ dados e laço

    public MaquinaEstadosChefe maquina() {
        return maquina;
    }

    public Parte parte(String nome) {
        return partes.get(nome);
    }

    public ParteMonstro parteEntidade(String nome) {
        for (ParteMonstro p : partesEntidade) {
            if (p.nome.equals(nome)) {
                return p;
            }
        }
        throw new IllegalArgumentException(nome);
    }

    public boolean quebrada(String nome) {
        Parte p = partes.get(nome);
        return p != null && p.quebrada();
    }

    public int estagio(String parte) {
        return entityData.get(estagioDe(parte));
    }

    protected void sincronizarEstagio(String nome, Parte p) {
        entityData.set(estagioDe(nome), p.quebrada() ? QUEBRADA : p.estagio());
    }

    /** Partes na primeira vez (com a vida salva), vida e velocidade do JSON a cada tick: o /reload vale para o mob vivo. */
    protected void aplicarDados(DadosMonstro.Criatura d) {
        criarPartes(d);
        var vida = getAttribute(Attributes.MAX_HEALTH);
        if (vida.getBaseValue() != d.vida()) {
            float fracao = getHealth() / getMaxHealth(); // 1 ao nascer; mantém o dano levado
            vida.setBaseValue(d.vida());
            setHealth(getMaxHealth() * fracao);
        }
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(d.velocidade());
        xpReward = (int) (double) d.numeros().getOrDefault("xp", 0.0);
    }

    protected void criarPartes(DadosMonstro.Criatura d) {
        if (!partes.isEmpty()) {
            return;
        }
        d.partes().forEach((nome, p) -> partes.put(nome, new Parte(nome, p.vida(), p.dureza(), p.exigeLamina(), p.estagios())));
        if (partesSalvas != null) {
            partes.forEach((nome, p) -> {
                if (partesSalvas.contains(nome)) {
                    p.restaurar(partesSalvas.getDouble(nome));
                    sincronizarEstagio(nome, p);
                }
            });
        }
    }

    @Override
    protected void customServerAiStep() {
        var dados = DadosMonstro.de(id());
        if (dados.isEmpty()) {
            return; // o erro já está no log (DadosMonstro)
        }
        DadosMonstro.Criatura d = dados.get();
        aplicarDados(d);
        antesDaLuta(d);
        Player alvo = escolherAlvo(d);

        MaquinaEstadosChefe.Estado antes = maquina.estado();
        RegistroAtaque ataqueAntes = maquina.ataque();
        String anim = maquina.tick();
        if (anim != null) {
            aoMudar(anim, antes, ataqueAntes, d);
        }

        switch (maquina.estado()) {
            case OCIOSO -> {
                if (distraido()) {
                    andarAteDistracao(); // ataque já avisado termina; o tempo da distração corre mesmo assim
                } else {
                    ocioso(alvo, d);
                }
            }
            case AVISO -> aviso(alvo, d);
            case GOLPE -> golpe(d);
            case RECUPERACAO, TOMBO -> getNavigation().stop();
        }
    }

    /**
     * Distrai por {@code ticks} até {@code ponto} (PLAN-0040, drone-chamariz), se não está distraído nem imune; depois
     * fica imune {@code imunidade} ticks. Dano não quebra a distração. Diz se pegou.
     */
    public boolean distrair(net.minecraft.world.phys.Vec3 ponto, int ticks, int imunidade) {
        if (!distracao.tentar(level().getGameTime(), ticks, imunidade)) {
            return false;
        }
        pontoDistracao = ponto;
        proximoCaminho = 0;
        return true;
    }

    public boolean distraido() {
        return distracao.ativa(level().getGameTime());
    }

    private void andarAteDistracao() {
        getLookControl().setLookAt(pontoDistracao.x, pontoDistracao.y, pontoDistracao.z, 30f, 30f);
        if (tickCount >= proximoCaminho) {
            proximoCaminho = tickCount + 10; // ritmo da busca de caminho, como em perseguir
            getNavigation().moveTo(pontoDistracao.x, pontoDistracao.y, pontoDistracao.z, 1.0);
        }
    }

    /** O que roda a cada tick antes da máquina de estados (o Caldrax: barra e respostas de chefão). */
    protected void antesDaLuta(DadosMonstro.Criatura d) {}

    /** Sem ataque: persegue o alvo e, fora da pausa, escolhe um ataque pela distância. Sem alvo, as metas de mob agem. */
    protected void ocioso(Player alvo, DadosMonstro.Criatura d) {
        if (alvo == null) {
            return;
        }
        getLookControl().setLookAt(alvo, 30f, 30f);
        if (pausa > 0) {
            pausa--;
            perseguir(alvo, d);
            return;
        }
        double dist = distanciaDeEscolha(alvo);
        List<Regras.Opcao> opcoes = escolha(d);
        String escolhido = Regras.escolher(opcoes, dist, List.copyOf(ultimos), acaso);
        if (escolhido == null) {
            // Nulo também quando o único ataque da distância foi proibido por repetição: aí ele repete (revisão, rodada 1).
            escolhido = Regras.escolher(opcoes, dist, List.of(), acaso);
        }
        if (escolhido == null || !alcanca(d.ataques().get(escolhido), alvo)) {
            perseguir(alvo, d);
        } else {
            iniciar(d.ataques().get(escolhido));
        }
    }

    /**
     * Se o ataque escolhido pela distância já pegaria o alvo; se não, persegue mais (PLAN-0029: o nadador, que chega por
     * cima ou por baixo, só ataca na altura da forma). Padrão: sempre.
     */
    protected boolean alcanca(RegistroAtaque a, Player alvo) {
        return true;
    }

    /**
     * Caminho novo a cada 10 a 20 ticks, mesmo com o anterior acabado: com o alvo inalcançável o caminho acaba a cada
     * tick, e busca de caminho por tick, com vários mobs, pesa no servidor (revisão, rodada 1).
     */
    protected void perseguir(Player alvo, DadosMonstro.Criatura d) {
        if (vezDeCaminho()) {
            getNavigation().moveTo(alvo, 1.0);
        }
    }

    /** Se já pode pedir caminho novo (um a cada 10 a 20 ticks); se pode, conta o pedido. Para quem anda diferente (o atirador recua). */
    protected boolean vezDeCaminho() {
        if (tickCount < proximoCaminho) {
            return false;
        }
        proximoCaminho = tickCount + 10 + acaso.nextInt(11);
        caminhos++;
        return true;
    }

    /** Quantos caminhos novos {@link #perseguir} pediu (testes). */
    public int caminhos() {
        return caminhos;
    }

    /**
     * A tabela de escolha como está agora; a criatura tira dela o ataque que a parte quebrada ou o estado proíbe
     * (PLAN-0028: o operário sem a porta, o sapo sem o alambique, o verme enterrado). Público para os testes.
     */
    public List<Regras.Opcao> escolha(DadosMonstro.Criatura d) {
        return d.escolha();
    }

    /** {@link #escolha} sem o ataque {@code fora}. */
    protected static List<Regras.Opcao> sem(List<Regras.Opcao> opcoes, String fora) {
        return opcoes.stream().filter(o -> !o.ataque().equals(fora)).toList();
    }

    /** A distância que a tabela de escolha lê (a ave, que ataca de cima, usa a horizontal). */
    protected double distanciaDeEscolha(Player alvo) {
        return distanceTo(alvo);
    }

    /** No aviso: parado, virado para o alvo. */
    protected void aviso(Player alvo, DadosMonstro.Criatura d) {
        getNavigation().stop();
        if (alvo != null) {
            yawGolpe = direcao(alvo);
        }
        virar(yawGolpe);
    }

    /** No golpe: acerta quem está na forma, uma vez, na janela. */
    protected void golpe(DadosMonstro.Criatura d) {
        getNavigation().stop();
        virar(yawGolpe);
        if (maquina.janelaAtiva()) {
            aplicarGolpe(efetivo(maquina.ataque(), d), d);
        }
    }

    /** O yaw que aponta deste monstro para o alvo. */
    protected float direcao(Entity alvo) {
        return (float) (Mth.atan2(alvo.getZ() - getZ(), alvo.getX() - getX()) * Mth.RAD_TO_DEG) - 90f;
    }

    /** Começa um ataque (público para os testes). */
    public void iniciar(RegistroAtaque a) {
        String anim = maquina.iniciar(a);
        if (anim != null) {
            ultimos.addLast(a.nome());
            while (ultimos.size() > 2) {
                ultimos.removeFirst();
            }
            yawGolpe = getYRot();
            getNavigation().stop();
            disparar(anim);
            tocar(somAviso(a.nome()));
        }
    }

    /**
     * Som do aviso de cada ataque: o telegraph é pose, som e brasa (Estilo Visual). O evento sai do nome,
     * {@code <id>.aviso.<ataque>} em {@link Sons}; nulo: sem som. Públicos para os testes.
     */
    public SoundEvent somAviso(String ataque) {
        return Sons.aviso(id(), ataque);
    }

    /** Som da entrada no golpe de cada ataque, {@code <id>.golpe.<ataque>}. */
    public SoundEvent somGolpe(String ataque) {
        return Sons.golpe(id(), ataque);
    }

    /** Ambiente, dano e morte por nome ({@code <id>.ambiente} etc.); sem evento, o do jogo base. Públicos para os testes. */
    @Override
    public SoundEvent getAmbientSound() {
        SoundEvent s = Sons.de(id() + ".ambiente");
        return s != null ? s : super.getAmbientSound();
    }

    @Override
    public SoundEvent getHurtSound(DamageSource fonte) {
        SoundEvent s = Sons.de(id() + ".dano");
        return s != null ? s : super.getHurtSound(fonte);
    }

    @Override
    public SoundEvent getDeathSound() {
        SoundEvent s = Sons.de(id() + ".morte");
        return s != null ? s : super.getDeathSound();
    }

    /** Hostil como {@code Monster} do jogo base: o {@code PathfinderMob} tocaria dano e morte em "Criaturas amigáveis". */
    @Override
    public SoundSource getSoundSource() {
        return SoundSource.HOSTILE;
    }

    /**
     * Ambiente só parado e sem alvo: aviso, golpe e recuperação ficam limpos para o telegraph, e quem persegue (também
     * {@code OCIOSO}) não cobre o aviso que vem a seguir (revisão, rodada 1: no bando, o ambiente é o sibilo da mordida).
     */
    @Override
    public void playAmbientSound() {
        if (maquina.estado() == MaquinaEstadosChefe.Estado.OCIOSO && getTarget() == null) {
            super.playAmbientSound();
        }
    }

    protected void tocar(SoundEvent som) {
        if (som != null) {
            level().playSound(null, getX(), getY(), getZ(), som, SoundSource.HOSTILE, 1f, 0.9f + acaso.nextFloat() * 0.2f);
        }
    }

    protected void aoMudar(String anim, MaquinaEstadosChefe.Estado antes, RegistroAtaque ataqueAntes, DadosMonstro.Criatura d) {
        if (maquina.estado() == MaquinaEstadosChefe.Estado.GOLPE) {
            atingidos.clear();
            tocar(somGolpe(maquina.ataque().nome()));
        }
        if (maquina.estado() == MaquinaEstadosChefe.Estado.OCIOSO) {
            pausa = d.pausaEntreAtaques();
        }
        disparar(anim);
    }

    protected void disparar(String anim) {
        if (!anim.equals("idle")) {
            triggerAnim(CONTROLADOR, anim);
        }
    }

    protected void virar(float yaw) {
        setYRot(yaw);
        yBodyRot = yaw;
        yHeadRot = yaw;
    }

    /** Fixa para onde o golpe vai (testes). */
    public void mirar(float yaw) {
        yawGolpe = yaw;
        virar(yaw);
    }

    /** O ataque com os efeitos das partes quebradas; sem efeito, o do JSON. */
    protected RegistroAtaque efetivo(RegistroAtaque a, DadosMonstro.Criatura d) {
        return a;
    }

    /** O ataque como está agora, com partes quebradas (testes). */
    public RegistroAtaque ataqueEfetivo(String nome) {
        var d = DadosMonstro.de(id()).orElseThrow();
        aplicarDados(d);
        return efetivo(d.ataques().get(nome), d);
    }

    /**
     * Dano a quem está na forma e à vista, uma vez por golpe. Golpe pesado desativa o escudo, como o Warden. A busca vai
     * até o alcance da forma (no mínimo 12, o raio de antes: PLAN-0024, costura com os chefões de golpe longo).
     */
    public void aplicarGolpe(RegistroAtaque a, DadosMonstro.Criatura d) {
        aplicarGolpe(a, d, new Vetor(getX(), getY(), getZ()), yawGolpe);
    }

    /**
     * A forma posta em outro ponto e direção (PLAN-0036, costura com a base: o desabamento da Toupeira tem uma caixa por
     * jogador, a emersão cai no ponto travado). {@code atingidos} é o do golpe: quem está em duas caixas leva uma vez.
     */
    public void aplicarGolpe(RegistroAtaque a, DadosMonstro.Criatura d, Vetor origem, float yaw) {
        var busca = getBoundingBox().move(origem.x() - getX(), origem.y() - getY(), origem.z() - getZ());
        for (Player p : level().getEntitiesOfClass(Player.class, busca.inflate(Math.max(12, a.forma().alcance())), Player::isAlive)) {
            if (p.isSpectator() || p.getAbilities().invulnerable || atingidos.contains(p.getUUID())
                    || io.github.dyegotkrd.vaporescama.jogador.Esquiva.ativa(p)) {
                continue; // quem esquiva não entra em atingidos: se a esquiva acaba dentro da janela, o golpe ainda pega
            }
            if (!naForma(a, origem, yaw, p) || golpeExigeVisao() && !hasLineOfSight(p) || !atinge(p, a)) {
                continue; // sem linha de visão o golpe não passa: a rajada da ave atravessava o teto (revisão, rodada 1)
            }
            atingidos.add(p.getUUID());
            if (a.pesado() && p.isBlocking()) {
                p.disableShield();
                p.getCooldowns().addCooldown(net.minecraft.world.item.Items.SHIELD, (int) d.numero("escudo_desativado"));
            }
            if (p.hurt(fonteDano(a), (float) a.dano())) {
                aoAcertar(p, a, d);
            }
            aoAtingir(p, a, d);
            if (derrubaMontaria(a) && p.getVehicle() instanceof Montaria m) {
                m.derrubar(p); // montaria é transporte: o golpe que derruba tira o piloto e a atordoa (PLAN-0037)
            }
        }
    }

    /** Se o golpe que pega o piloto o derruba da montaria (PLAN-0037). Padrão: golpe pesado; chefão, todo golpe ({@link Chefe}). */
    protected boolean derrubaMontaria(RegistroAtaque a) {
        return a.pesado();
    }

    /**
     * O jogador está na forma do golpe? Padrão: a forma no plano, girada pelo {@code yaw} do golpe (o da sobrecarga de
     * {@link #aplicarGolpe}, PLAN-0036); montado, testa a posição da montaria: sentado no alto, o piloto ficaria fora de
     * quase toda forma (PLAN-0037). A vespa (PLAN-0035) mira em três dimensões: a rajada é um feixe até o alvo, o rasante
     * só pega o trecho da linha que ela já percorreu.
     */
    protected boolean naForma(RegistroAtaque a, Vetor origem, float yaw, Player p) {
        Entity onde = p.getVehicle() instanceof Montaria m ? m : p;
        return a.forma().contem(origem, yaw, new Vetor(onde.getX(), onde.getY() + 0.1, onde.getZ()));
    }

    /** Depois do dano em quem o golpe pegou: o efeito do ataque além do dano (a teia da aranha prende). */
    protected void aoAtingir(Player p, RegistroAtaque a, DadosMonstro.Criatura d) {}

    /**
     * Efeito da criatura no jogador que o golpe acertou de verdade (PLAN-0028: lentidão do cabo, veneno do cuspe): quem
     * esquivou, ficou fora da forma, atrás de parede ou bloqueou não passa por aqui.
     */
    protected void aoAcertar(Player p, RegistroAtaque a, DadosMonstro.Criatura d) {}

    /** Se o golpe pega este jogador, além da forma e da visão (PLAN-0029: a descarga da enguia só pega quem está na água). */
    protected boolean atinge(Player p, RegistroAtaque a) {
        return true;
    }

    /** Mob só acerta quem vê (revisão do PLAN-0010, rodada 1). O Caldrax não: o jato erguido e o golpe em área da arena são dele. */
    protected boolean golpeExigeVisao() {
        return true;
    }

    /**
     * Partículas em linha reta de {@code comprimento} blocos na direção do golpe, a {@code altura} do chão: o cabo, a
     * mira e o tiro (PLAN-0028). Só aparência; o acerto é da forma.
     */
    protected void rastro(net.minecraft.core.particles.ParticleOptions particula, double comprimento, double altura) {
        if (level() instanceof ServerLevel s) {
            float r = yawGolpe * Mth.DEG_TO_RAD;
            for (double t = 0.5; t <= comprimento; t += 0.5) {
                s.sendParticles(particula, getX() - Mth.sin(r) * t, getY() + altura, getZ() + Mth.cos(r) * t, 1, 0, 0, 0, 0);
            }
        }
    }

    /** O tipo de dano de cada ataque: ataque de mob, salvo o que a criatura diz ser vapor. */
    protected DamageSource fonteDano(RegistroAtaque a) {
        return damageSources().mobAttack(this);
    }

    // ------------------------------------------------------------------ partes

    @Override
    public boolean isMultipartEntity() {
        return partesEntidade.length > 0;
    }

    @Override
    public PartEntity<?>[] getParts() {
        return partesEntidade;
    }

    @Override
    public void setId(int id) {
        super.setId(id);
        for (int i = 0; i < partesEntidade.length; i++) {
            partesEntidade[i].setId(id + i + 1);
        }
    }

    protected void colocar(ParteMonstro p, double fx, double fz, double frente, double cima) {
        colocar(p, fx, fz, frente, 0, cima);
    }

    /** Com deslocamento lateral ({@code direita} positivo: à direita de quem olha para a frente; PLAN-0024, pernas). */
    protected void colocar(ParteMonstro p, double fx, double fz, double frente, double direita, double cima) {
        p.setOldPosAndRot();
        p.setPos(getX() + fx * frente - fz * direita, getY() + cima, getZ() + fz * frente + fx * direita);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        posicionarPartes();
    }

    /** Dano por golpe na parte (o Caldrax aplica o teto de chefão). */
    protected float limitarParte(float dano) {
        return dano;
    }

    /**
     * Golpe numa caixa, antes de a parte (se tiver vida própria) receber: a cabeça do Caldrax e as pernas da aranha
     * acumulam tombo aqui. Fora da invulnerabilidade do corpo.
     */
    protected void golpeEmCaixa(ParteMonstro parte, DamageSource fonte, float limitado, DadosMonstro.Criatura d) {}

    /**
     * Parte que, no estado de agora, não se deixa atingir: o golpe de jogador ricocheteia como em dureza acima do corte
     * (a porta da fornalha do Colosso fechada, PLAN-0033). Padrão: nenhuma.
     */
    protected boolean parteFechada(String nome) {
        return false;
    }

    /**
     * A parte ricocheteia agora por estado, qualquer que seja o corte (PLAN-0036, costura com a base: a broca da Toupeira
     * girando). Padrão: nunca; o ricochete pela dureza segue em {@link Parte#receber}.
     */
    protected boolean ricocheteiaAgora(String parte) {
        return false;
    }

    /** Golpe numa parte: decide parte e ricochete; o corpo leva o dano que sobra. Só golpe de jogador danifica a parte. */
    public boolean hurtParte(ParteMonstro parte, DamageSource fonte, float dano) {
        if (level().isClientSide() || isInvulnerableTo(fonte)) {
            return false;
        }
        var dados = DadosMonstro.de(id());
        if (dados.isEmpty()) {
            return hurt(fonte, dano);
        }
        DadosMonstro.Criatura d = dados.get();
        aplicarDados(d);
        if (invulnerableTime > 10) {
            return hurt(fonte, dano); // dentro da invulnerabilidade do corpo, a parte também não sente o golpe
        }
        float limitado = limitarParte(dano);
        Parte p = partes.get(parte.nome);
        golpeEmCaixa(parte, fonte, limitado, d);
        if (p == null) {
            return hurt(fonte, dano);
        }
        if (fonte.getEntity() instanceof Player quem) {
            // dano_parte do Caçador depois do teto (PLAN-0017): o golpe no teto também ganha, até teto × (1 + perk); só na parte
            limitado *= (float) (1 + io.github.dyegotkrd.vaporescama.rpg.ProgressoJogador.perk(quem, "dano_parte"));
        }
        double antes = p.vida();
        Golpe g = golpe(fonte, limitado);
        // parteFechada (0033) e ricocheteiaAgora (0036) fazem o mesmo; unificar é a TASK-0133
        Parte.Resultado r = g.deJogador() && !p.quebrada() && (parteFechada(parte.nome) || ricocheteiaAgora(parte.nome))
                ? Parte.Resultado.RICOCHETE : p.receber(g);
        // Só jogador de verdade: FakePlayer (deployer de outro mod) entraria no n e levaria uma fatia que ninguém recebe
        if (fonte.getEntity() instanceof net.minecraft.server.level.ServerPlayer quem
                && !(quem instanceof net.neoforged.neoforge.common.util.FakePlayer) && antes > p.vida()) {
            danoPartes.computeIfAbsent(parte.nome, k -> new HashMap<>()).merge(quem.getUUID(), (antes - p.vida()) / p.vidaMaxima(), Double::sum);
        }
        sincronizarEstagio(parte.nome, p);
        if (fonte.getEntity() instanceof net.minecraft.server.level.ServerPlayer quem) {
            perksDoGolpe(quem, parte.nome, p, r);
        }
        if (r == Parte.Resultado.RICOCHETE) {
            if (level() instanceof ServerLevel s) {
                s.sendParticles(ParticleTypes.ELECTRIC_SPARK, parte.getX(), parte.getY() + 0.5, parte.getZ(), 10, 0.2, 0.2, 0.2, 0.3);
            }
            level().playSound(null, parte.blockPosition(), Sons.RICOCHETE.get(), SoundSource.HOSTILE, 1f, 1f);
            return hurt(fonte, (float) Regras.ricochete(dano, d.numero("fracao_ricochete")));
        }
        if (r == Parte.Resultado.QUEBROU) {
            disparar("break." + parte.nome);
            level().playSound(null, parte.blockPosition(), Sons.QUEBRA_PARTE.get(), SoundSource.HOSTILE, 1f, 1f);
            aoQuebrar(parte, d);
            var contribuicao = danoPartes.remove(parte.nome);
            if (fonte.getEntity() instanceof net.minecraft.server.level.ServerPlayer quem) {
                repartirXp(parte.nome, p, contribuicao == null ? Map.of() : contribuicao, quem);
            }
        }
        return hurt(fonte, dano);
    }

    /**
     * Perks do golpe numa parte (PLAN-0038): {@code ler_parte} mostra na barra de ação quanto falta para quebrar (a parte
     * que ficou inteira); {@code folego_golpe} devolve essa fração do fôlego máximo a cada golpe que a parte sentiu (sem
     * ricochete).
     */
    private void perksDoGolpe(net.minecraft.server.level.ServerPlayer quem, String nome, Parte p, Parte.Resultado r) {
        var perks = io.github.dyegotkrd.vaporescama.rpg.ProgressoJogador.perks(quem);
        if (perks.getOrDefault("ler_parte", 0.0) >= 1 && !p.quebrada()) {
            String chave = "vaporescama.parte." + chaveParte(nome);
            quem.displayClientMessage(net.minecraft.network.chat.Component.translatable("vaporescama.perk.ler_parte.barra",
                    net.minecraft.network.chat.Component.translatableWithFallback(chave, nome),
                    Math.round(100 * p.vida() / p.vidaMaxima()) + "%"), true);
        }
        double folego = perks.getOrDefault("folego_golpe", 0.0);
        if (folego > 0 && r != Parte.Resultado.RICOCHETE) {
            io.github.dyegotkrd.vaporescama.jogador.Esquiva.devolverFolego(quem, folego);
        }
    }

    /**
     * XP da parte quebrada (PLAN-0017): quem quebrou e quem contribuiu com a opção {@code contribuicaoMinima} da vida da
     * parte, repartido por {@link Regras#repartirParte}; só quem está no servidor recebe.
     */
    private void repartirXp(String nome, Parte p, Map<UUID, Double> contribuicao, net.minecraft.server.level.ServerPlayer quem) {
        var r = io.github.dyegotkrd.vaporescama.rpg.DadosRpg.regras();
        if (r == null) {
            return;
        }
        String chave = "parte:" + id() + "/" + chaveParte(nome);
        Regras.repartirParte(contribuicao, 1, io.github.dyegotkrd.vaporescama.ConfigServidor.CONTRIBUICAO_MINIMA.get(),
                quem.getUUID(), r.xpPorTipo().getOrDefault("parte", 0), r.parteFatorPorJogador(), r.partePiso()).forEach((id, xp) -> {
            var j = id.equals(quem.getUUID()) ? quem : quem.server.getPlayerList().getPlayer(id);
            if (j != null) {
                io.github.dyegotkrd.vaporescama.rpg.ProgressoJogador.ganhar(j, chave, xp);
            }
        });
    }

    /** O nome da parte na chave de descoberta; partes iguais (as pernas da aranha) contam como uma (PLAN-0025). */
    protected String chaveParte(String nome) {
        return nome;
    }

    /** Solta um drop na altura da parte (a parte cai na hora da quebra). */
    protected void soltar(ParteMonstro parte, ItemStack drop) {
        if (!drop.isEmpty()) {
            spawnAtLocation(drop, (float) (parte.getY() - getY()));
        }
    }

    /** O golpe como a parte o recebe: tipo pelas tags vaporescama:laminas e martelos, corte pelo data map vaporescama:equipamento (público para os testes). */
    public static Golpe golpe(DamageSource fonte, float dano) {
        boolean jogador = fonte.getEntity() instanceof Player;
        if (io.github.dyegotkrd.vaporescama.equipamento.ArmaDeFogo.ehBala(fonte)) {
            // Tiro de arma de fogo (PLAN-0032): corte da arma na mão mais bala_perfurante; a flecha segue com corte 0
            return new Golpe(dano, jogador, Golpe.Tipo.BALA, io.github.dyegotkrd.vaporescama.equipamento.ArmaDeFogo.corte(fonte));
        }
        if (fonte.getDirectEntity() instanceof Projectile) {
            return new Golpe(dano, jogador, Golpe.Tipo.BALA, 0);
        }
        if (!(fonte.getEntity() instanceof Player p)) {
            return new Golpe(dano, false, Golpe.Tipo.OUTRO, 0);
        }
        ItemStack arma = p.getMainHandItem();
        // Por tag (PLAN-0009): arma de outro mod entra por dado; fora das duas tags é OUTRO.
        Golpe.Tipo tipo = arma.is(Equipamento.LAMINAS) ? Golpe.Tipo.LAMINA
                : arma.is(Equipamento.MARTELOS) ? Golpe.Tipo.MARTELO : Golpe.Tipo.OUTRO;
        return new Golpe(dano, true, tipo, Equipamento.corte(arma));
    }

    // ------------------------------------------------------------------ morte e salvar

    /** Ticks da morte; a animação {@code death} cabe neles. */
    protected int duracaoMorte() {
        return 20;
    }

    @Override
    public void die(DamageSource fonte) {
        super.die(fonte);
        if (!level().isClientSide()) {
            getNavigation().stop();
            triggerAnim(CONTROLADOR, "death");
        }
    }

    @Override
    protected void tickDeath() {
        if (++deathTime >= duracaoMorte() && !level().isClientSide() && !isRemoved()) {
            level().broadcastEntityEvent(this, (byte) 60); // fumaça de morte do jogo base
            remove(RemovalReason.KILLED);
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        CompoundTag p = new CompoundTag();
        partes.forEach((nome, parte) -> p.putDouble(nome, parte.vida()));
        // Carregado e salvo de novo sem um tick (chunk que sai logo), as partes ainda não existem: grava o que leu.
        tag.put("partes", partes.isEmpty() && partesSalvas != null ? partesSalvas.copy() : p);
        CompoundTag dano = new CompoundTag();
        danoPartes.forEach((nome, porJogador) -> {
            CompoundTag j = new CompoundTag();
            porJogador.forEach((id, v) -> j.putDouble(id.toString(), v));
            dano.put(nome, j);
        });
        tag.put("danoPartesFracao", dano);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        partesSalvas = tag.getCompound("partes");
        danoPartes.clear();
        // "danoPartesFracao": save de antes do PLAN-0017, vazio (só quem quebra recebe). A chave "danoPartes" da primeira
        // versão desta branch (vida absoluta, nunca publicada) é ignorada: o fator em que foi medida não ficou gravado.
        CompoundTag dano = tag.getCompound("danoPartesFracao");
        for (String nome : dano.getAllKeys()) {
            CompoundTag j = dano.getCompound(nome);
            Map<UUID, Double> porJogador = new HashMap<>();
            j.getAllKeys().forEach(id -> porJogador.put(UUID.fromString(id), j.getDouble(id)));
            danoPartes.put(nome, porJogador);
        }
    }

    // ------------------------------------------------------------------ animação

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controladores) {
        var controlador = new AnimationController<>(this, CONTROLADOR, 4, estado -> estado.setAndContinue(base(estado.isMoving())));
        for (String nome : disparaveis()) {
            // DEFAULT: vale o "loop" do .animation.json (death segura); fonte única do tipo de loop.
            controlador.triggerableAnim(nome, RawAnimation.begin().then(nome, Animation.LoopType.DEFAULT));
        }
        controladores.add(controlador);
    }

    /** A animação de fundo, andando ou parado (o verme enterrado tem as dele). */
    protected RawAnimation base(boolean andando) {
        return andando ? WALK : IDLE;
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
