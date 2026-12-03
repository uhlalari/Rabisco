# Rabisco

Um paint para Android, feito para a S Pen do Galaxy S25 Ultra. É uma volta ao paint de quando a gente era criança, aquele da casinha, do sol e das montanhas, misturando desenho de colorir com mão livre.

## O que dá para fazer

- Desenhar com caneta, lápis, pena caligráfica e marca-texto, que respondem à pressão e à inclinação da S Pen.
- Colorir: vem com a casinha, o sol e as montanhas, e aceita uma foto da galeria. O contorno fica sempre por cima da tinta.
- Pintar áreas inteiras com o balde e usar carimbos (estrela, coração, flor, sol, casinha e nuvem).
- Traçar retas com a régua de dois dedos e brincar com a simetria em espelho, caleidoscópio ou espiral.
- Parar a caneta no fim do traço para ele virar reta, círculo ou retângulo.
- Pegar uma cor do desenho com o conta-gotas (segurando o botão da caneta no ar).
- Ver o desenho se refazendo traço a traço e salvar em PNG ou em vídeo.

## Como é feito

Projeto em módulos: `:core:domain` (Kotlin puro, com a lógica dos pincéis e testes na JVM), `:core:designsystem` (tema e componentes), `:feature:canvas` (tela de desenho em Compose, no padrão MVI) e `:app`.

O app não acessa a internet: a permissão de rede é removida no manifest. O microfone é opcional e, se ligado nos ajustes, só mede o volume, sem gravar nada.

## Como rodar

Requisitos: Android Studio recente, JDK 17+ e Android SDK 35.

```bash
./gradlew :app:installDebug
```

```bash
./gradlew test
```

Para incluir desenhos de colorir no app, coloque as imagens (traço escuro em fundo claro) em `app/src/main/assets/coloring/`.
