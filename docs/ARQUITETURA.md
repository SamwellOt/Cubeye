# Arquitetura do CubeEye

## 1. Visão geral

```
┌──────────────────────────────────────────────────────────────────┐
│ UI (Jetpack Compose)                                             │
│ Home · Scan · Review · Analysis · Learn · CaseDetail · Settings  │
└───────────────▲──────────────────────────────────────────────────┘
                │ estado (StateFlow / mutableStateOf)
┌───────────────┴──────────────────────────────────────────────────┐
│ CubeEyeViewModel                                                 │
│  scanner · solver · métricas · coach · catálogo · preferências   │
└───────▲───────────────▲────────────────▲────────────────▲────────┘
        │               │                │                │
┌───────┴──────┐ ┌──────┴───────┐ ┌──────┴──────┐ ┌───────┴───────┐
│ scan/        │ │ cube/        │ │ method/     │ │ analysis/     │
│ CIELAB       │ │ FaceletCube  │ │ CoachEngine │ │ Metrics       │
│ k-means      │ │ CubieCube    │ │ F2lSolver   │ │ distribuição  │
│ Hungarian    │ │ Notation     │ │ StageSolvers│ │ TPS           │
│ ScanSession  │ │ validação    │ │ PairSearch  │ │ dificuldade   │
└──────────────┘ └──────┬───────┘ └──────┬──────┘ └───────────────┘
                        │                │
                 ┌──────┴───────┐ ┌──────┴───────┐
                 │ solver/      │ │ alg/         │
                 │ min2phase    │ │ AlgRepository│
                 │ (MIT)        │ │ CaseRecognizer│
                 └──────────────┘ └──────────────┘
```

Tudo roda **offline**. Nenhuma imagem ou estado sai do dispositivo.

---

## 2. Estrutura de arquivos

```
app/src/main/java/com/cubeye/
├── MainActivity.kt
├── cube/
│   ├── CubeModel.kt        # Face, Vec3, Sticker, geometria 3D, FaceletCube
│   ├── CubieCube.kt        # representação cubie, conversão, validação, moves
│   └── Notation.kt         # parser de notação, rotações, inversa física
├── solver/
│   └── Kociemba.kt         # bridge min2phase, scrambles
├── method/
│   ├── Predicates.kt       # etapas (cruz, F2L, OLL, blocos, CMLL, LSE…)
│   ├── Method.kt           # catálogo de métodos e etapas
│   ├── CoachEngine.kt      # “próximo passo” por método
│   ├── F2lSolver.kt        # pool de algoritmos + fallback
│   ├── PairSearchSolver.kt # IDA* para um par (cruz/pares preservados)
│   └── StageSolvers.kt     # BFS exato da cruz e do EOLine
├── alg/
│   ├── AlgRepository.kt    # JSON, reconhecimento, assinaturas
│   └── Rotations.kt        # 24 orientações do cubo
├── analysis/
│   └── Metrics.kt          # complexidade, raridade, TPS, comparação
├── scan/
│   ├── ColorMath.kt        # sRGB↔Lab, distância, Hungarian
│   └── ScanSession.kt      # captura, clustering, montagem, FaceSampler, FaceGrid
└── ui/
    ├── Theme.kt, Components.kt, CubeEyeViewModel.kt, CubeEyeApp.kt
    ├── camera/CameraScanner.kt
    ├── components/Cube3DView.kt, CubeNet.kt
    └── screens/…
```

Dados: `app/src/main/assets/algs/*.json` (729 casos 3×3, ~290 KB).

---

## 3. Modelo do cubo

### 3.1 FaceletCube

`IntArray(54)` com o índice da face (0..5) de cada adesivo. Ordem:
`U(0..8), R(9..17), F(18..26), D(27..35), L(36..44), B(45..53)`,
row-major em cada face.

### 3.2 Geometria 3D

Cada adesivo tem posição e normal em `{-1,0,1}³`. Um movimento é
`LayerTurn(axis, layers, quarterTurns)`; a permutação é gerada aplicando a
rotação 3D aos adesivos da camada e buscando o adesivo com a nova
`(posição, normal)`. Isso evita tabelas manuais e garante que `M/E/S` e
`x/y/z` sejam coerentes.

- 18 movimentos base: `U U2 U' R R2 R' F F2 F' D D2 D' L L2 L' B B2 B'`.
- `M` segue L, `E` segue D, `S` segue F; `x/y/z` seguem R/U/F.
- `Notation.applyWithRotationUndo` simula o efeito físico de um algoritmo com
  rotações: aplica os movimentos e desfaz a rotação líquida no final.
- `Notation.inverseState` calcula a permutação física inversa (não é inversão de
  tokens). É isso que permite gerar estados de caso corretos para ZBLL com `M x`.

### 3.3 CubieCube

Ordem Kociemba:
- cantos: `URF UFL ULB UBR DFR DLF DBL DBR`
- arestas: `UR UF UL UB DR DF DL DB FR FL BL BR`

Conversão facelet↔cubie por conjuntos de cores; validação:
- cada peça aparece exatamente uma vez;
- soma das torções ≡ 0 (mod 3);
- soma dos flips ≡ 0 (mod 2);
- paridade de cantos = paridade de arestas;
- 9 adesivos de cada cor e centros corretos.

`FaceletCube.validate()` captura estados impossíveis sem lançar exceção — o
scanner usa isso para pedir correção.

---

## 4. Scanner

### 4.1 Captura

`CameraScanner` (CameraX):
- `PreviewView` + `ImageAnalysis` com `OUTPUT_IMAGE_FORMAT_RGBA_8888`;
- o analisador só converte o frame quando `CaptureController.requested`;
- `ImageProxy.toBitmap()` + rotação por `imageInfo.rotationDegrees`;
- fallback gracioso quando não há câmera (emulador): card + galeria/manual;
- permissão via `ActivityResultContracts.RequestPermission`.

`FaceSampler` amostra as 9 células e calcula uma média robusta em CIELAB
(descarta sombras e estouros). No scan manual/foto usa o recorte central fixo
(62% do menor lado). No vídeo 360° usa `sampleAdaptive`: as duas linhas internas
da grade e as duas bordas da face (as ranhuras escuras entre adesivos e a borda
do cubo) são detectadas no perfil de luminância do quadro central (90% do menor
lado) e os 9 centros são extrapolados a partir delas, o que adapta a amostragem
à distância, ao deslocamento e à inclinação do cubo. Um quadro só é aceito se a
grade completa for encontrada e cada mancha for dominada por uma cor de adesivo,
o que descarta quadros no meio do giro.

### 4.2 Classificação

`ScanSession`:
1. 6 faces × 9 = 54 pontos Lab;
2. sementes = os 6 centros;
3. k-means (24 iterações) mantendo a ordem das sementes;
4. matriz de custo 54×54 (cada cor tem 9 slots) + penalidade para forçar o
   centro de cada face na sua própria cor;
5. **Hungarian** → atribuição global ótima;
6. validação física + qualidade (distância média).

Vantagem: não depende de faixas HSV nem de iluminação perfeita.

### 4.3 Revisão

`CubeNet` desenha o net padrão (U acima de F, L F R B no meio, D abaixo).
Toque em qualquer célula → `vm.setCell(face,row,col,color)`. A paleta seleciona
a cor. A validação aparece em tempo real.

### 4.4 Última camada (3 faces)

`LastLayerRecognizer` recebe U + F + R na orientação canônica (U com F para
baixo; F/R com U para cima). Como o F2L está resolvido, todo slot da última
camada tem uma peça com adesivo U:

1. os 15 adesivos visíveis são agrupados em cores **por matiz (a,b)**, não por
   distância Lab completa: as três fotos têm exposição/balanço de branco
   diferentes, e ignorar a luminosidade faz a mesma cor agrupar entre fotos.
   U/F/R vêm dos centros; as duas cores laterais restantes são nomeadas pelos
   pares opostos padrão;
   as fotos também passam pelo `sampleAdaptive` quando a grade 3×3 é detectada;
2. a orientação de cantos/arestas é lida da face U mais os adesivos laterais;
   a torção do canto ULB fecha pela soma de torções;
3. as **288 permutações** compatíveis (4! × 4! / paridade) são enumeradas e
   filtradas pelas 15 cores visíveis;
4. o caso vem sempre do candidato de menor custo de cor. O resultado só é dado
   como verificado se a fórmula também servir para **todos** os candidatos que a
   cor não distingue dele (custo a até 6 do melhor) e nenhuma célula estiver em
   dúvida. Para OLL, o PLL depois
   do algoritmo é previsto aplicando a fórmula a cada candidato.

A matemática de 3 faces para a última camada está em `docs/PESQUISA.md`.

### 4.5 Vídeo multi-frame

`MultiFrameSession` acumula faces por cor de centro e funde observações célula a
célula (mediana robusta). `FaceStabilizer` só aceita uma face depois de alguns
quadros consecutivos com pouca variação, e o `sampleAdaptive` do `FaceSampler`
descarta quadros sem uma grade 3×3 limpa (giro no meio, quina ou fundo). O fluxo
guia o usuário a girar o cubo
em torno do eixo vertical (4 laterais, começando em F) e depois pede U e D; o
`MultiFrameAssembler` reordena para U,R,F,D,L,B e reutiliza o `ScanSession`.
Além da ordem preferida, ele testa as 24 atribuições das quatro laterais a
F/R/B/L e escolhe a primeira que passa na validação física, o que tolera giro
no sentido contrário ou uma volta incompleta.

---

## 5. Solver e coach

### 5.1 min2phase

`Kociemba.solve(cube, maxDepth, probeMax, probeMin)`:
- inicializa `Search` (~200 ms) uma vez;
- retorna uma sequência de ≤22 movimentos;
- **verifica defensivamente** que a sequência resolve o cubo antes de devolver;
- `solveBest` tenta 20, 21 e 22 e fica com a menor.

### 5.2 Cruz e EOLine

`StageSolvers`:
- **Cruz**: codifica os 4 meios D em 20 bits (slot 4 bits + orientação 1 bit),
  BFS a partir de resolvido, tabela de 1 MB.
- **EOLine**: orientação das 12 arestas (12 bits) + slots de DF/DB (8 bits),
  BFS de 2²⁰ estados.
- Caminho reconstruído descendo a distância; retorna movimentos base.

### 5.3 F2L

`F2lSolver`:
- pool de algoritmos F2L (41 casos, todas as variações);
- para cada slot, tenta 4 rotações `y` × 4 AUF × todos os algoritmos;
- aplica no estado real, exige:
  - par alvo resolvido;
  - cruz resolvida;
  - pares já resolvidos preservados;
  - (ZZ) EO preservado;
- escolhe a sequência mais curta;
- se nada servir, `PairSearchSolver` (IDA*) com heurística:
  `max(distPar, distCruz, distParesPreservados, eo/4)`; movimentos restritos a
  `U/D/R/L/F2/B2` no modo ZZ.

### 5.4 Reconhecimento de casos

`CaseRecognizer`:
- `kindFor(setId)`: OLL/PLL/COLL/CMLL/ZBLL/LSE;
- cada algoritmo é “fechado” com a rotação que devolve o cubo à pegada inicial
  (`Notation.closingRotation`), inclusive após giros largos e de fatia;
- para cada caso, `representative` calcula o estado que o algoritmo resolve e
  confere a pré-condição;
- índice: assinatura → (caso, alg, AUF final), com os 4 AUFs finais;
- reconhecimento: 24 rotações (com as cores renomeadas pelos centros) × 4 AUFs
  iniciais, assinatura, look-up;
- fórmula devolvida: rotação + AUF + alg + rotação inversa + AUF, conferida no
  estado real. As alternativas passam pela mesma adaptação;
- cobertura testada: 284/284 estados de PLL e 7488/7488 de ZBLL.

Assinaturas:
- OLL: `co[0..3]` + `eo[0..3]`;
- PLL: `cp[0..3]` + `ep[0..3]`;
- COLL: cantos (cp+co);
- CMLL: cantos (cp+co);
- ZBLL: cantos + arestas (cp,co,ep,eo);
- LSE: 6 arestas (peça:orientação).

### 5.5 Coach

`CoachEngine.analyze(cube, method)` retorna `CoachReport`:
- etapa atual, progresso, título, descrição;
- fórmula (quando aplicável);
- alternativas, nome do caso, dica, subpassos;
- IDs para “estudar este caso”.

Métodos com reconhecimento completo/parcial:
- **CFOP**: cruz (BFS), F2L (pool+IDA*), OLL/PLL (índice);
- **Roux**: FB/SB (detecção + dica de peças), CMLL/LSE (índice);
- **ZZ**: EOLine (BFS), ZZF2L (F2L com EO), ZBLL/OCLL/PLL;
- **LBL**: cruz, camadas, cruz do topo, OLL/PLL;
- **Kociemba**: solução two-phase.

Métodos só de catálogo/roadmap: Petrus, Mehta, APB, LEOR, Nautilus, 8533.

---

## 6. Métricas

`Metrics.compute(cube, solution, tps)`:

- `solutionMoves`: tamanho da solução two-phase;
- `piecesSolved`: 0..20;
- `f2lPairs`: 0..4;
- `cfopStage`: Cruz/F2L/OLL/PLL/Resolvido;
- **dificuldade** 0..100, exibida com o detalhamento das três parcelas:
  `60·d/20` (distância) + `25·(20−peças)/20` (peças pendentes) +
  `15·orientação` (orientação pendente). Como quase todo embaralhamento
  aleatório tem `d` entre 17 e 20, um cubo aleatório fica tipicamente entre
  80 e 100; o que diferencia um caso é a etapa do método, não a nota;
- **raridade**: distribuição de distâncias do cube20 (0..20) → `P(≤d)`,
  `P(=d)`, estados naquela distância, informação condicional em bits. As
  contagens de 16 em diante são aproximadas, então as probabilidades são
  normalizadas pela soma da própria tabela (nunca passam de 100%);
- **velocidade**: tabela de TPS (1,2 … 12) × 57 movimentos CFOP;
- **comparação**: Kociemba/CFOP/Roux/ZZ/LBL, movimentos, segundos, razão de
  eficiência;
- **nota**: distância 20 = “Deus”, 17–18 = típico, ≤5 = fácil.

`Docs/PESQUISA.md` explica por que a solução two-phase é “quase ótima”, não uma
prova de optimalidade.

---

## 7. UI

- **Home**: hero, 3D, atalhos, features, métodos, como funciona.
- **Scan**: câmera/overlay/guia por face, miniaturas, galeria, manual.
- **Review**: net editável, paleta, validação, resolver.
- **Analysis**: cubo 3D com playback, solução, tabs de método, coach com a
  lista de etapas do método (concluídas, “AGORA” e próximas), métricas e mapa
  do estado.
- **Learn**: biblioteca por método, busca, progresso.
- **CaseList/CaseDetail**: casos, algoritmos, setup, playback, “aprendido”.
- **Settings**: TPS, método padrão, privacidade, licenças, reset.

Componentes próprios:
- `Cube3DView`: projeção isométrica, 27 adesivos, yaw 0–3, highlight de face;
- `CubeNet`: net 4×3, tap para editar;
- `FormulaCard`, `MoveChip`, `MetricCard`, `Pill`.

---

## 8. Testes

95 testes JVM (`app/src/test`):

- geometria/moves: 4 voltas = identidade, sexy move ordem 6, inverso de scramble,
  roundtrip cubie, tabelas padrão do Kociemba, rotações normalizadas;
- solver: 8 scrambles aleatórios + random-state, solução ≤22 e verificação;
- etapas: cruz e EOLine em 20 scrambles cada;
- F2L: 4 scrambles completos e ZZ F2L com EO;
- reconhecimento: 672 casos, 0 falhas/0 colisões;
- coach: fórmulas de CFOP/OLL/PLL aplicadas e verificadas;
- scanner: Hungarian + reconstrução sintética de 5 scrambles + caso ambíguo +
  detecção das linhas internas da grade 3×3 no perfil de luminância;
- última camada: 57 OLL e 21 PLL a partir de U+F+R, AUF, ruído, esquema de
  cores alternativo e exposição/balanço de branco diferentes por foto;
- vídeo: fusão de observações, estabilidade e montagem nos dois sentidos;
- métricas: faixas válidas, parcelas somam a nota e cubo resolvido = 0.

Comando: `./gradlew testDebugUnitTest`.

---

## 9. Limitações conhecidas

1. **Scanner de 6 faces** (não 3–4) para solução completa; limitação matemática.
2. **Roux FB/SB** são detecção + dica, não fórmula completa (construção
   intuitiva). CMLL/LSE têm fórmula.
3. **Métodos de catálogo** (Petrus, Mehta, APB, LEOR, Nautilus, 8533) mostram
   roadmap, não reconhecimento de etapa.
4. **ELL** fora do reconhecimento automático (2 casos ambíguos); catálogo OK.
5. **Sem smart cube** ainda; integração planejada.
6. **Persistência** de progresso/TPS via SharedPreferences; sem conta/nuvem.
7. **Vídeo multi-frame** acumula as 4 laterais e pede U/D guiados; ainda não
   detecta pose/face completa em uma única imagem (scan 3+3 continua no roteiro).
8. **Última camada (3 faces)** exige F2L resolvido e esquema padrão de opostos;
   sem isso, use o scanner de 6 faces.
9. **2×2/4×4** aparecem na base de dados, mas a UI filtra 3×3.

---

## 10. Como estender

- **Novo conjunto de algoritmos**: adicionar JSON em `assets/algs`, mapear em
  `CaseRecognizer.kinds`, definir assinatura e pré-condição, rodar o teste de
  reconhecimento.
- **Novo método**: adicionar entrada em `Method`, implementar um ramo em
  `CoachEngine`, adicionar predicados em `Predicates`.
- **Novo solver de etapa**: seguir o padrão de `StageSolvers` (BFS/IDA*) e
  devolver `List<String>`.
- **Smart cube**: criar `ble/GanCube.kt` com GATT + AES e alimentar
  `FaceletCube`/timer.
