# Linha Própria — Refatoração 04

Esta versão continua a organização gradual do projeto Java/Swing, preservando a lógica e os dados do jogo.

## O que mudou

- Recursos gráficos compartilhados foram extraídos de `LinhaPropria.java` para `RenderAssets.java`.
- A nova classe centraliza a paleta de cores, a textura procedural da grama, o desenho de faces e o painel decorativo de janela.
- `LinhaPropria.java` continua responsável pela cena e pela lógica de desenho do mundo; esta etapa não altera regras de jogo nem o formato do salvamento.

## Como executar

Execute `Jogar.bat`. O arquivo compila os fontes antes de iniciar o jogo.

Requisito: JDK 21 ou superior.
"# city-transport-tycoon" 
