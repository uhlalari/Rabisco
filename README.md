# Rabisco

App de desenho para Android feito para a S Pen do Galaxy S25 Ultra. A proposta é simples, um paint, mas construído como referência de engenharia: domínio puro testável, fluxo unidirecional, design system próprio e um app que não acessa a rede.

## O que ele faz

**Pincéis com física de verdade.** Cada pincel lê pressão, inclinação e orientação da caneta:

| Pincel | Comportamento |
|---|---|
| Caneta técnica | Traço sólido, quase constante; a pressão engrossa pouco |
| Lápis | Fino em pé; ao deitar a S Pen o traço alarga e clareia, como a lateral do grafite |
| Pena caligráfica | A largura depende do ângulo entre o movimento e a ponta, que gira junto com a caneta |
| Marca-texto | Largo e translúcido, misturado em `Multiply` como tinta de marca-texto |
| Borracha | Apaga de verdade (`BlendMode.Clear`), sem pintar de branco |

**Integração com a S Pen**

- Cursor fantasma (hover): antes de encostar, um contorno mostra o tamanho, o alongamento pela inclinação e a direção da caneta.
- Botão lateral: segurar enquanto desenha apaga; um clique no ar abre um menu radial na ponta da caneta; dois cliques voltam ao pincel anterior. A ponta-borracha (`TOOL_TYPE_ERASER`) também apaga.
- Latência baixa: `requestUnbufferedDispatch` entrega cada amostra sem esperar o quadro, o histórico do `MotionEvent` é todo aproveitado e o `MotionEventPredictor` desenha alguns milissegundos à frente.
- Rejeição de palma: com a caneta perto da tela os dedos são ignorados, e toques que o sistema marca como cancelados descartam o traço.

**Assistência de traço**

- Segure para encaixar: pare a caneta no fim do traço e o rabisco vira reta, elipse ou retângulo perfeito (inclusive rotacionados), com vibração de confirmação.
- Estabilizador de corda em quatro níveis, para arte-final sem tremor.
- Simetria em espelho, quatro lados ou caleidoscópio de oito.
- Spline Catmull-Rom preenche lacunas em curvas rápidas.

**Interface**

- Modo zen: com a caneta na tela, as barras somem e sobra só o papel.
- Gestos: dois dedos desfazem, três refazem, pinça dá zoom e gira, um dedo arrasta (no modo só caneta).
- HUD com pressão, inclinação e giro ao vivo, e o zoom atual (tocar volta para 100%).
- Salva PNG em `Imagens/Rabisco`.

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
    end
    subgraph domain[":core:domain (JVM puro)"]
        BE[BrushEngine]
        ST[RopeStabilizer]
        SR[ShapeRecognizer]
        H[DrawingHistory]
        SY[SymmetryProjector]
        VT[ViewTransform]
    end
    subgraph ds[":core:designsystem"]
        T[RabiscoTheme + tokens]
        K[ToolButton, ColorSwatch, ...]
    end
    C --> VM
    C --> E
    VM --> BE & ST & SR & H & SY & VT
    IR --> BE
    S --> K
```

- **`:core:domain`** é Kotlin puro, sem Android nem Compose. Toda a matemática (pincéis, estabilizador, reconhecimento de formas, histórico, simetria, transformação de visualização) roda e é testada na JVM. Value objects (`Pressure`, `Tilt`, `Orientation`, `BrushSize`) saneiam `NaN` e valores fora de faixa vindos do driver na construção.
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
- **Sem backup nem transferência de dados** (`allowBackup=false` e `data_extraction_rules` excluindo tudo).
- **Anti-tapjacking:** `filterTouchesWhenObscured` na área de desenho e `setHideOverlayWindows(true)` esconde sobreposições de outros apps.
- **Sem permissão de armazenamento:** a exportação usa o MediaStore com `IS_PENDING` e apaga o registro em qualquer falha. O PNG não carrega EXIF nem localização.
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

## Próximas ideias

- Textura de papel procedural (ruído) para lápis e carvão
- Mistura de cores em pincel molhado
- Régua e compasso com trava magnética
- Conta-gotas com lupa
- Time-lapse do desenho em MP4
- Camadas
