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
