# Vapor & Escama

Mod de Minecraft (NeoForge 1.21.1) steampunk: monstros com partes quebráveis cujas peças viram máquinas a vapor. Nome provisório; modid `vaporescama`.

## Como rodar

Requer JDK 21. Na máquina do Dyego vem do Homebrew:

```bash
export JAVA_HOME="$(brew --prefix openjdk@21)"
./gradlew runClient    # cliente com o mod
./gradlew runServer    # servidor dedicado (aceite o EULA em run/eula.txt)
./gradlew runData      # regenera src/generated/resources
```

## Como testar

```bash
./gradlew build                # compila; JUnit configurado, ainda sem testes
./gradlew runGameTestServer    # GameTests e sai
```

Dois clientes na mesma máquina, para testar multiplayer: `./gradlew runServer`, `./gradlew runClient` e `./gradlew runClient2` (pasta `run-cliente2/`, usuário `Jogador2`), conectando em `127.0.0.1`.

## Servidor dos amigos

```bash
./servidor/atualizar-lpd.sh    # compila e troca o mod no servidor da VPS (scp + docker compose restart)
./gradlew pacoteAmigos         # build/vapor-escama-amigos-<versão>.zip: jars do mod e do GeckoLib + LEIAME
```

## Licença

O código (`src/main/java`, `src/test`, `tools/`) é MIT. Arte (`textures`, `geo`, `animations`) e sons (`sounds`) têm todos os direitos reservados, com inclusão do mod sem alteração em modpacks permitida; sons de terceiros seguem a licença de origem em `CREDITOS.md`. Detalhe em `LICENSE`.
