# Vapor & Escama

Mod de Minecraft (NeoForge 1.21.1, Java 21, GeckoLib 4.x): caçada de monstros cujas partes viram máquinas a vapor.

## Conhecimento

A base de conhecimento deste projeto vive no vault:
`~/Documentos/GitHub/KB_Dyego/KB_DYEGO/10 - Projetos/Vapor & Escama/`

**Leia antes de mexer no código:**
- `Regras Invioláveis.md`
- `Vapor & Escama — MOC.md`
- `Repositórios/vapor-escama.md`

Sessão de trabalho com skills e agentes:
`cd "$HOME/Documentos/GitHub/KB_Dyego/KB_DYEGO" && claude --add-dir "$HOME/Documentos/GitHub/vapor-escama"`

## Comandos

`export JAVA_HOME="$(brew --prefix openjdk@21)"`, depois `./gradlew build`, `./gradlew runGameTestServer`, `./gradlew runData`, `./gradlew runClient`, `./gradlew runServer`.

## Receptor de FE dos testes

Com `neoforge.enabledGameTestNamespaces` contendo `vaporescama`, a **magnetita** (`minecraft:lodestone`) aceita FE: é o receptor dos GameTests (`teste/ReceptorFeTeste.java`). O `build.gradle` liga a propriedade só no `runGameTestServer`; no `runClient`, no `runServer` e no jar de quem joga, a magnetita não aceita FE.
