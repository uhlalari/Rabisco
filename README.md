# Rabisco

App de desenho para Android feito para a S Pen do Galaxy S25 Ultra. É uma volta ao paint de quando a gente era criança, aquele da casinha, do sol e das montanhas, misturando desenho de colorir com mão livre. Por baixo, foi construído com cuidado: domínio puro testável, fluxo unidirecional, design system próprio e um app que não acessa a rede.

## O que ele faz

**Pincéis com física de verdade.** Cada pincel lê pressão, inclinação e orientação da caneta:

| Pincel | Comportamento |
|---|---|
| Caneta técnica | Traço sólido, quase constante; a pressão engrossa pouco |
| Lápis | Fino em pé; ao deitar a S Pen o traço alarga e clareia, como a lateral do grafite |
| Pena caligráfica | A largura depende do ângulo entre o movimento e a ponta, que gira junto com a caneta |
| Marca-texto | Largo e translúcido, misturado em `Multiply` como tinta de marca-texto |
| Aquarela | Translúcida em `Multiply`. Apertar forte deixa gotas que escorrem para onde o celular está inclinado (`TYPE_GRAVITY`), misturam com a cor que encontram e secam em poças |
| Carvão | Traço granulado que solta pó em volta. Sacudir o celular ou assoprar no microfone espalha o pó como sombreado, e o que fica fraco cai da folha |
| Carimbo | Estrela, coração, flor, sol, casinha ou nuvem, girando junto com a orientação da S Pen. O contorno aparece antes de encostar |
| Balde | Pinta a área fechada, segurando nos contornos do desenho de colorir e nos traços |
| Borracha | Apaga de verdade (`BlendMode.Clear`), sem pintar de branco |

**Integração com a S Pen**

- Cursor fantasma (hover): antes de encostar, um contorno mostra o tamanho, o alongamento pela inclinação e a direção da caneta.
- Botão lateral: segurar enquanto desenha apaga; com a caneta bem inclinada, vira esfuminho e arrasta a tinta que já está no papel. Segurar no ar abre um conta-gotas com lupa que pega a cor ao soltar. Um clique no ar abre um menu radial na ponta da caneta; dois cliques voltam ao pincel anterior. A ponta-borracha (`TOOL_TYPE_ERASER`) também apaga.
- Textura tátil: cada pincel tem sua vibração enquanto desenha, com `VibrationEffect.Composition`. O lápis arranha em micro-pulsos que aceleram com a velocidade, o carvão é áspero, a pena só dá um clique nas curvas fechadas e a régua raspa enquanto a caneta desliza na borda.
- Latência baixa: `requestUnbufferedDispatch` entrega cada amostra sem esperar o quadro, o histórico do `MotionEvent` é todo aproveitado e o `MotionEventPredictor` desenha alguns milissegundos à frente.
- Rejeição de palma: com a caneta perto da tela os dedos são ignorados, e toques que o sistema marca como cancelados descartam o traço.

**Assistência de traço**

- Segure para encaixar: pare a caneta no fim do traço e o rabisco vira reta, elipse ou retângulo perfeito (inclusive rotacionados), com vibração de confirmação.
- Estabilizador de corda em quatro níveis, para arte-final sem tremor.
- Simetria em espelho, quatro lados, caleidoscópio de oito ou espiral, em que cada cópia gira e encolhe conforme a pressão.
- Régua de dois dedos: com a S Pen perto da tela, dois dedos apoiados viram uma régua, e a caneta gruda magneticamente na borda.
- Folha com nível: o modo horizonte trava o papel no mundo com o `TYPE_ROTATION_VECTOR`, então girar o celular é como girar a folha na mesa. O modo compasso fixa um alfinete no centro e o traço anda em arco em volta dele.
- Spline Catmull-Rom preenche lacunas em curvas rápidas.

**Interface**

- Modo zen: com a caneta na tela, as barras somem e sobra só o papel.
- Gestos: dois dedos desfazem, três refazem, pinça dá zoom e gira, um dedo arrasta (no modo só caneta).
- HUD com pressão, inclinação e giro ao vivo, e o zoom atual (tocar volta para 100%).
- Desenhos de colorir: vem com a casinha, o sol e as montanhas, mostra as imagens guardadas no app e aceita uma foto da galeria. O contorno fica sempre por cima da tinta, como num livro de colorir.
- Replay: o desenho se refaz traço a traço, porque cada traço guarda posição, pressão, inclinação e tempo. Pausas longas são encurtadas.
- Salva PNG em `Imagens/Rabisco` e, quando você quer compartilhar, gera o time-lapse em MP4 (`MediaCodec`, H.264) em `Filmes/Rabisco`.

## Arquitetura

```mermaid
flowchart LR
    subgraph app[":app"]
        A[MainActivity] --> C[AppContainer]
    end
    subgraph feature[":feature:canvas"]
        V[StylusInputView] --> R[CanvasInputRouter]
        R -->|CanvasInput| VM[CanvasViewModel]
        VM -->|CanvasState| S[CanvasScreen]
        S --> D[DrawingSurface]
        D --> IR[InkRenderer]
        D --> DR[DocumentRasterizer]
        E[MediaStorePngExporter]
        M[Mp4TimelapseExporter]
        SE[DeviceSensors + MicrophoneLevel]
    end
    subgraph domain[":core:domain (JVM puro)"]
        BE[BrushEngine]
        ST[RopeStabilizer]
        SR[ShapeRecognizer]
        H[DrawingHistory]
        SY[SymmetryProjector]
        VT[ViewTransform]
        WP[WetPaint + CharcoalDust]
        G[Ruler, Compass, HorizonLock]
        RT[ReplayTimeline]
    end
    subgraph ds[":core:designsystem"]
        T[RabiscoTheme + tokens]
        K[ToolButton, ColorSwatch, ...]
    end
    C --> VM
    C --> E & M
    SE -->|CanvasIntent| VM
    VM --> BE & ST & SR & H & SY & VT & WP & G & RT
    IR --> BE
    S --> K
```

- **`:core:domain`** é Kotlin puro, sem Android nem Compose. Toda a matemática (pincéis, estabilizador, reconhecimento de formas, histórico, simetria, física da tinta molhada e do pó, régua e compasso, balde, textura tátil, replay) roda e é testada na JVM. Value objects (`Pressure`, `Tilt`, `Orientation`, `BrushSize`) saneiam `NaN` e valores fora de faixa vindos do driver na construção.
- **`:core:designsystem`** guarda tokens semânticos (cores, espaçamentos, tamanhos, formas) via `CompositionLocal` e os componentes atômicos. Nenhum alvo clicável fica abaixo de 48dp.
- **`:feature:canvas`** segue MVI: `CanvasIntent` entra, `CanvasState` imutável sai, efeitos únicos (vibração, mensagens) saem como `CanvasEvent`. A fronteira com o hardware é o `CanvasInputRouter`: daí para dentro ninguém conhece `MotionEvent`.
- **`:app`** é a raiz de composição. A injeção é por construtor num `AppContainer` explícito, sem framework: com poucas dependências, o compilador verifica o grafo e o build não paga geração de código.

### Decisões de desempenho

- Traços confirmados ficam num bitmap fora da tela, desenhado de forma incremental. Só desfazer e limpar redesenham tudo, então o custo por quadro não cresce com o desenho.
- Os traços são guardados no espaço do documento. Zoom e rotação não tocam no desenho.
- Pincéis translúcidos são desenhados numa camada com `BlendMode.Src`, para as juntas dos segmentos não acumularem alfa.
- `Stroke` tem igualdade por identidade: comparar estados a 240 Hz custa O(traços), não O(pontos).
- Limites contra exaustão de memória: 20 mil amostras por traço e 100 edições no histórico (a edição mais antiga deixa de ser reversível, mas o desenho fica).

## Segurança

- **Sem rede.** O manifest remove `INTERNET` e `ACCESS_NETWORK_STATE` com `tools:node="remove"`, então nenhuma dependência consegue reintroduzir acesso à rede.
- **Microfone só como medidor:** a permissão `RECORD_AUDIO` é opcional e só é pedida quando você liga "assoprar para limpar". O app lê o nível de cada bloco de áudio para reconhecer o sopro e descarta o som na hora: nada é gravado nem salvo.
- **Vibração** (`VIBRATE`) para a textura tátil, que pode ser desligada nos ajustes.
- **Sem backup nem transferência de dados** (`allowBackup=false` e `data_extraction_rules` excluindo tudo).
- **Anti-tapjacking:** `filterTouchesWhenObscured` na área de desenho e `setHideOverlayWindows(true)` esconde sobreposições de outros apps.
- **Sem permissão de armazenamento:** a exportação usa o MediaStore com `IS_PENDING` e apaga o registro em qualquer falha. O PNG e o MP4 não carregam EXIF nem localização. A foto da galeria entra pelo seletor do sistema, sem acesso ao resto das imagens.
- **Release endurecido:** R8 com minificação e remoção de recursos, todos os `Log` removidos do binário, assinatura lida de `keystore.properties` ou de variáveis de ambiente (nunca versionada).
- **Entrada saneada:** coordenadas inválidas são descartadas e cada eixo da caneta passa por value objects com faixa garantida.

## Como rodar

Requisitos: Android Studio recente, JDK 17+ e Android SDK 35.

```bash
./gradlew :app:installDebug
```

```bash
./gradlew test
```

Para assinar o release, copie `keystore.properties.example` para `keystore.properties` e preencha.

Para incluir desenhos de colorir no app, coloque as imagens (PNG, JPG ou WebP, traço escuro em fundo claro) em `app/src/main/assets/coloring/`. Elas aparecem sozinhas na lista.

## Próximas ideias

- Textura de papel procedural (ruído) para lápis e carvão
- Camadas
- Mais desenhos de colorir prontos
- Exportar o replay também como GIF
