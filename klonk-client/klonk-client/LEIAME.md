# Klonk Client

Abra o menu no jogo com **Shift direito**.

## 1.21.1 (Fabric)
1. Instale o JDK 21 e o Gradle 8.10.
2. Nesta pasta, rode `gradle build`.
3. Copie `build/libs/klonk-client-1.0.0.jar` para a pasta `mods`, junto com o Fabric API.

## 1.8.9 (Forge)
1. Baixe um template Forge 1.8.9 (ex.: github.com/nea89o/Forge1.8.9Template) e apague o código de exemplo.
2. Copie `core/com` e `forge-1.8.9/com` para `src/main/java`.
3. Defina a codificação UTF-8 no build, rode `gradlew build` e coloque o jar em `mods`.

## Recursos exclusivos
- **Treino W-Tap:** mostra quantos ms depois do golpe você voltou a andar, ou se não fez o reset.
- **Placar de Troca:** acertos x golpes levados nos últimos 8 segundos.
- **Relatório de luta:** aparece 5 s após a última troca de golpes.

Confira as regras do servidor antes de usar o Auto Sprint ou qualquer mod.
