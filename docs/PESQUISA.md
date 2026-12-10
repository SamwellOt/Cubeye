# Pesquisa — CubeEye

> Levantamento feito em dezembro de 2026 para responder a uma pergunta central:
> **é possível filmar 3–4 faces e ainda assim sugerir a fórmula certa?**
> A resposta curta é: para a **solução completa**, não; para a **última camada**, sim.
> O app foi desenhado em cima dessa distinção.

---

## 1. O limite matemático de 3–4 faces

Um 3×3×3 tem 54 adesivos, 6 centros, 8 cantos e 12 arestas. Os centros são fixos
entre si (definem o esquema de cores); o estado é dado pela permutação e orientação
das 20 peças.

O resultado mais importante que encontramos é o artigo de **Eigler (2026)**,
*“How Much of a Rubik’s Cube Does a Three-Face Photograph Determine?”*
(DOI [10.5281/zenodo.23831558](https://doi.org/10.5281/zenodo.23831558)):

| Faces observadas | O que se sabe |
|---|---|
| 3 faces adjacentes monocromáticas | exatamente **96** completações legais (não únicas) |
| 4 faces completas | **nunca** determinam o estado de forma única (prova para os dois casos geométricos) |
| 5 faces completas | **não garantem** reconstrução única (contraexemplo explícito) |
| 6 faces completas | **necessárias e suficientes** para garantia universal |

Consequências práticas:

1. **Não é possível prometer uma solução completa a partir de 3 ou 4 faces.**
   O cubo escondido pode estar em dezenas ou milhares de configurações compatíveis.
2. **É possível prometer a fórmula da última camada** quando o usuário confirma que
   o F2L (ou os blocos, no Roux) está resolvido. OLL depende só da face U; PLL pode
   ser reconhecido com **2 lados adjacentes + U** (técnica conhecida como
   *2-sided PLL recognition*).
3. **Duas fotos de 3 faces** (uma de cada canto oposto) cobrem as 6 faces e são a
   forma mais rápida de escanear um cubo inteiro. É o que apps como o Cube Magic X
   fazem. O CubeEye já entrega o caminho confiável de 6 capturas e tem o modo de
   duas vistas no roteiro.
4. **Vídeo com rotação** resolve o problema naturalmente: ao girar o cubo, as faces
   escondidas aparecem. O rastreamento quadro a quadro + fusão de observações é a
   evolução do scanner.

### Por que 96?

Com 3 faces adjacentes visíveis (por exemplo U, F, R), você vê 27 adesivos. Desses,
9 pertencem a peças completamente escondidas (o canto DBL, as arestas BL, DB e DL)
e 18 são adesivos parciais de peças que também têm adesivos escondidos. As peças
restantes são identificáveis por conjuntos de cores, mas as 4 peças escondidas
podem ser distribuídas de várias formas compatíveis com paridade e orientação.
Eigler conta exatamente **96** completações legais para o caso mais simples
(3 faces monocromáticas com centros corretos). Para um scan real, com 27 adesivos
específicos, o número costuma ser bem menor — mas raramente 1.

O CubeEye usa essa verdade de forma explícita: o scanner guia 6 faces, o modo
de última camada usa 3 faces com F2L confirmado, o vídeo acumula as faces
laterais e a tela de revisão permite corrigir. A matemática está documentada na
tela de configurações e no roteiro de produto.

---

## 2. Reconhecimento por câmera — estado da arte

### 2.1 Abordagens que funcionam

| Abordagem | Como funciona | Prós | Contras |
|---|---|---|---|
| **Grade guiada + amostragem** | overlay 3×3; usuário alinha a face; amostra o centro de cada célula | simples, robusta, barata | exige alinhamento; vulnerável a sombras |
| **Detecção de contornos + homografia** | Canny/contornos → quadriláteros → perspectiva → grade | funciona em ângulo/distância | sensível a fundo e iluminação |
| **Clustering global de cor** | todos os 54 adesivos em CIELAB; k-means + 9 por cor | robusto a luz e esquema de cores | precisa de todos os adesivos |
| **Classificador neural** | YOLO/TFLite para achar adesivos/faces | tolera ângulo e ruído | modelo, dataset, latência |
| **Vídeo multi-frame** | voto majoritário por adesivo ao longo do tempo | reduz erro e cobre faces escondidas | rastreamento e pose |

Projetos de referência:

- **Jorkoh/RubiksScanAndSolve** (Android, Kotlin, CameraX, NDK, OpenCV):
  detecta **3 faces ao mesmo tempo**, usa **k-means/CIELAB** em vez de faixas HSV
  fixas, e integra **min2phase**. É a referência mais próxima do nosso scanner.
  <https://github.com/Jorkoh/RubiksScanAndSolve>
- **cjurjiu/RubikDetector-Android**: biblioteca C++/Android para achar uma face
  em vídeo; base do projeto acima. <https://github.com/cjurjiu/RubikDetector-Android>
- **Nourjennane/rubiks-cube-scanner**: pipeline Python (HSV), validação física,
  solver e visualização 3D. <https://github.com/Nourjennane/rubiks-cube-scanner>
- **qbr** (kkoomen): webcam + OpenCV + modo de calibração de cores.
  <https://github.com/kkoomen/qbr>
- **Szostak21/Cube_Solver**: C++17 + OpenCV, clustering HSV com capacidade 9,
  Kociemba. <https://github.com/Szostak21/Cube_Solver>
- **pdadhikary/rubiksolver**: Canny + RANSAC para achar a grade e classificar por
  matiz/saturação. <https://github.com/pdadhikary/rubiksolver>
- **CamCube**: modelo Teachable Machine/TFLite para classificar adesivos.
  <https://github.com/JayPatel1309/CamCube>
- **Stanford (Ng, 2012)**: duas imagens de 3 faces, compensação de iluminação,
  classificação por pixel e restrições de peças; 94% de acerto.
  <https://stacks.stanford.edu/file/druid:yj296hj2790/Ng_Rubiks%20Cube_Reconstruction_from_Images.pdf>
- **Huawei / ICSPS 2022**: monocular + KNN para amarelo/laranja/vermelho e
  geometria para saber se o cubo está girando ou parado.
  <https://ieeexplore.ieee.org/document/10218571>
- **DeepCubeA** (Agostinelli et al., 2019): RL profundo para resolver, não para
  perceber — útil como referência de que busca clássica ainda é mais prática.

### 2.2 O que o CubeEye faz

1. **6 capturas guiadas** (U, R, F, D, L, B) com overlay 3×3.
2. Amostragem de 9 manchas por face → **54 pontos em CIELAB**.
3. **k-means global** com os 6 centros como sementes.
4. **Atribuição húngara** com capacidade exata de **9 adesivos por cor** — não é
   um limiar de HSV; é uma atribuição global ótima.
5. **Revisão em net** com correção célula a célula e validação física.
6. **Modo última camada (3 faces)**: U + F + R; OLL pela face U e PLL por
   *2-sided recognition* (288 permutações compatíveis, fórmula validada).
7. **Vídeo 360°**: acumula as 4 faces laterais com estabilidade por quadro e
   fusão por adesivo; pede U/D no fim para fechar as 6.
8. Fallback para **galeria** e **modo manual** (importante em emuladores e para
   fotos já tiradas).

O clustering global é o principal diferencial de robustez: ele funciona com
iluminação uneven, white balance ruim e até com esquemas de cores não padrão,
porque não assume que “vermelho = RGB(255,0,0)”.

---

## 3. Solvers

### 3.1 Kociemba two-phase

A referência prática é o **min2phase**, de Shuang Chen:

- implementação do algoritmo de duas fases de Herbert Kociemba;
- licença **dupla GPLv3/MIT** (usamos a opção MIT);
- ~1 MB de tabelas, init ~200 ms, solução média ~19–20 movimentos;
- usado por csTimer e TNoodle;
- <https://github.com/cs0x7f/min2phase>

Outras implementações estudadas:

- **cube.js** (MIT): two-phase em JS; init ~4–5 s no navegador.
  <https://github.com/ldez/cubejs>
- **cubing.js** (GPL-3.0): excelente para visualização e `Alg`, mas GPL — evita
  acoplamento com app fechado.
- **kewb** (Rust) e **cuber** (Dart, MIT): portas do two-phase.
- **torjusti/cube-solver** (MIT): two-phase + solvers de etapa (cross, FB, EOLine,
  XCross). Foi referência para a ideia de “solver por etapa”.
- **RubiksCube-TwophaseSolver** (Kociemba, GPL-3.0): referência conceitual.

### 3.2 Números que importam

- **God’s number**: 20 no HTM (meia-volta conta 1), 26 no QTM. Prova em 2010
  (Rokicki, Kociemba, Davidson, Dethridge) e 2014 (QTM).
- ~490 milhões de estados exigem exatamente 20 movimentos; a maioria fica em 17–18.
- **43.252.003.274.489.856.000** estados legais.
- O CubeEye usa a distribuição de distâncias para calcular a “raridade” do estado
  e a probabilidade de um embaralhamento aleatório estar a ≤ N movimentos.

### 3.3 Solvers de etapa

Para o coach não basta resolver o cubo: é preciso resolver **a etapa certa** sem
quebrar o que já foi feito.

- **Cruz**: BFS exato sobre as 4 arestas D (12P4·2⁴ = 190.080 estados), tabela
  de 1 MB, solução ótima em HTM.
- **EOLine (ZZ)**: BFS sobre orientação das 12 arestas + posições de DF/DB
  (~2²⁰ estados), solução ótima.
- **F2L**: tenta todos os algoritmos de F2L publicados, em todos os slots, com
  AUF e rotações; valida no cubo real que o par resolveu e que a cruz/pares já
  prontos não quebraram. Se nenhum servir, cai para **IDA\*** com heurística de
  par (576 estados por slot) + cruz + peças preservadas.
- **OLL/PLL/COLL/CMLL/ZBLL/LSE**: reconhecimento por assinatura, descrito abaixo.

---

## 4. Métodos e algoritmos

### 4.1 Contagens médias

| Método | Movimentos médios | Ideia |
|---|---:|---|
| CFOP | 57,5 | cruz, 4 pares F2L, OLL, PLL |
| Roux | ~48 | 2 blocos 1×2×3, CMLL, LSE |
| ZZ | ~52 | EOLine, F2L sem rotações, LL |
| Petrus | ~55 | bloco 2×2×2, 2×2×3, EO, F2L, LL |
| Mehta | ~50 | bloco, belt, 6CO, 6CP, L5EP |
| APB | ~50 | bloco 2×2×3, EO, LXS, ZBLL |
| LEOR | ~50 | bloco esquerdo, EO, bloco direito, LL |
| Nautilus | ~55 | blocos, EO, L5C/L5E |
| Camada por camada | ~110 | método iniciante |
| Kociemba | ~20 | two-phase quase ótimo |

### 4.2 Conjuntos de algoritmos

| Conjunto | Casos | Uso |
|---|---:|---|
| F2L | 41 | CFOP |
| OLL | 57 | CFOP |
| PLL | 21 | CFOP |
| COLL | 40 | CFOP/ZZ |
| CMLL | 42 | Roux |
| LSE | 15 | Roux |
| ZBLL | 472 (493 com PLL) | CFOP/ZZ/APB |
| WV/SV/VLS/1LLL | 27/27/184/3915 | avançado |
| ELL | 25 | arestas da última camada |

Fontes de dados usadas no app (todas MIT ou equivalentes):

- **cellonty/cube-trainer** (MIT): 390 casos, 1.511 algoritmos, verificados no
  simulador. Usamos F2L, OLL, PLL, 2-Look, COLL, CMLL, LSE, ELL.
  <https://github.com/cellonty/cube-trainer>
- **@moishy/algsets** (MIT): 472 ZBLL + outros conjuntos, reconhecimento derivado
  dos próprios algoritmos. <https://github.com/moishy-r/moishy-cubing>
- **SpeedCubeDB** e **CubeSkills**: fonte original comunitária.
- **Roman Strakhov / ZBLL trainer**: referência histórica de ZBLL.
- **NexusTimer** (GPL): não usado no app; apenas referência de UI.

### 4.3 Reconhecimento de casos

O CubeEye não mantém uma tabela manual de “qual é o caso”. Para cada caso:

1. pega o algoritmo publicado;
2. calcula a **permutação física inversa** (não é só inverter os tokens — `x/y/z`
   são mudanças de referencial, e `M/S` movem centros);
3. aplica ao cubo resolvido para obter o estado-representante;
4. valida que o algoritmo realmente resolve aquele estado;
5. tenta as **24 orientações** do cubo e as 4 AUF;
6. grava assinaturas de orientação/permutação.

No reconhecimento, o estado atual é testado nas 24 orientações e 4 AUF; a
assinatura é comparada com o índice. Isso torna o reconhecedor independente da
orientação em que o usuário segura o cubo e robusto a algoritmos com rotações.

Resultado dos testes: **672 casos** (OLL 57, PLL 21, COLL 40, CMLL 42, ZBLL 472,
LSE 15) reconhecidos, **0 colisões**. ELL ficou fora do reconhecimento automático
(2 casos ambíguos), mas continua no catálogo.

---

## 5. Velocidade, TPS e recordes

- Recorde mundial de **single**: 2,51 s (Xuanyi Geng, Guangzhou Grand Open 2026).
- Recorde de **média de 5**: 3,51 s (Yiheng Wang, Hefei 2026).
- Top solvers sustentam **>10 TPS** em CFOP; 12–15 TPS em picos.
- O CubeEye estima tempos por TPS:
  - 1,2 TPS (iniciante) · 2,0 (casual) · 3,0 (intermediário) · 4,5 (avançado)
    · 6,0 (expert) · 9,0 (elite) · 12,0 (recorde).
- A comparação “Kociemba 20 movimentos vs CFOP 57” mostra o custo de eficiência
  de cada método; o app exibe isso em barras.

---

## 6. Smart cubes (opcional, roteiro)

Integração com cubos Bluetooth é o próximo grande salto de “coach”:

- **GAN Gen2/Gen3/Gen4**: BLE, AES-128, chave derivada do MAC (soma módulo 255,
  não XOR), pacotes de 16/20 bytes, eventos de movimento e giroscópio.
- Bibliotecas: `gan-web-bluetooth` (TypeScript), `tpscube` (Rust),
  `blueroux` (TypeScript), `gan-i3-356-bluetooth`.
- Em Android nativo, o MAC é acessível diretamente, o que simplifica a derivação
  da chave em relação ao Web Bluetooth.
- Com smart cube, o app pode reconstruir o solve inteiro, medir TPS, separar
  reconhecimento/execução e validar algoritmos automaticamente.

---

## 7. Concorrentes e o que aprender com eles

| App | Destaque | Lacuna que o CubeEye explora |
|---|---|---|
| **CubersDen** | scanner 6 faces offline, curso, ZBLL 472, smart cube | coach por etapa menos “explica o porquê” |
| **CuberPal** | análise de vídeo com IA, ZBLL, timer, plano | foco em CFOP; pouca matemática de estado |
| **Cube Coach** | câmera + smart cube + 70 ZBLL + arena | gamificação; cobertura de métodos menor |
| **CFOPTrainer** | trainer CFOP + smart cube + cross trainer | quase só CFOP |
| **Cube Magic X** | **2 vistas de 3 faces**, 11 métodos | reconhecimento de etapa superficial |
| **CubeNook** | GAN i4, 119 casos CFOP | escopo CFOP |
| **acubemy** | splits por método (CFOP/Roux/ZZ) | depende de smart cube |

O espaço do CubeEye: **offline, matemático, multi-método e honesto sobre o que
cada scan permite**. Em vez de prometer “3 faces resolvem tudo”, ele explica por
que não e oferece o modo certo para cada objetivo.

---

## 8.Referências

1. Eigler, J. (2026). *How Much of a Rubik’s Cube Does a Three-Face Photograph Determine?* Zenodo. <https://doi.org/10.5281/zenodo.23831558>
2. Rokicki, T., Kociemba, H., Davidson, M., Dethridge, J. (2010). *God’s Number is 20*. <https://cube20.org/>
3. Kociemba, H. *Two-Phase Algorithm*. <https://kociemba.org/cube.htm>
4. Chen, S. *min2phase*. <https://github.com/cs0x7f/min2phase>
5. Jorkoh. *RubiksScanAndSolve*. <https://github.com/Jorkoh/RubiksScanAndSolve>
6. Jurjiu, C. *RubikDetector-Android*. <https://github.com/cjurjiu/RubikDetector-Android>
7. Nourjennane. *rubiks-cube-scanner*. <https://github.com/Nourjennane/rubiks-cube-scanner>
8. kkoomen. *qbr*. <https://github.com/kkoomen/qbr>
9. Szostak, M. *Cube_Solver*. <https://github.com/Szostak21/Cube_Solver>
10. Ng, J. (2012). *Automated Rubik’s Cube Recognition*. Stanford.
11. Agostinelli, F. et al. (2019). *Solving the Rubik’s Cube with Deep Reinforcement Learning and Search* (DeepCubeA).
12. SpeedCubeDB. <https://speedcubedb.com/>
13. SpeedSolving Wiki — CFOP, Roux, ZZ, ZBLL, COLL, CMLL, LSE.
14. cellonty/cube-trainer (MIT). <https://github.com/cellonty/cube-trainer>
15. moishy-r/moishy-cubing (MIT). <https://github.com/moishy-r/moishy-cubing>
16. WCA — records and regulations. <https://worldcubeassociation.org/results/records>
17. GAN smart cube protocol notes: `gan-web-bluetooth`, `tpscube`, `blueroux`.
18. Cubing notation: J Perm, Ruwix, Sebastiano Tronto, CubeTools.
