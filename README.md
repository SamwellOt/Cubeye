# CubeEye 🧊📷

**Aponte. Escaneie. Resolva.** Um app Android offline que lê um cubo mágico pela
câmera, mostra a fórmula da próxima etapa em **CFOP, Roux, ZZ, LBL e Kociemba**
e explica a complexidade do estado com matemática de verdade (não só “20
movimentos”).

<p align="center">
  <img src="docs/screens/home.png" width="220" alt="Home">
  <img src="docs/screens/analysis-solution.png" width="220" alt="Análise">
  <img src="docs/screens/analysis-metrics.png" width="220" alt="Métricas">
</p>
<p align="center">
  <img src="docs/screens/learn.png" width="220" alt="Aprender">
  <img src="docs/screens/case-detail.png" width="220" alt="Caso">
  <img src="docs/screens/review.png" width="220" alt="Revisão">
</p>
<p align="center">
  <img src="docs/screens/last-layer.png" width="220" alt="Última camada">
  <img src="docs/screens/video-mode.png" width="220" alt="Vídeo 360°">
</p>

---

## ✨ O que o app faz

- **Scanner de 6 faces** com overlay 3×3, amostragem em **CIELAB**, k-means
  global e atribuição húngara com **exatamente 9 adesivos por cor**. Funciona
  com luz irregular e esquemas de cor diferentes.
- **Modo última camada (3 faces)**: confirma o F2L e lê U + F + R para
  reconhecer **OLL** pela face U e **PLL por *2-sided recognition***, com
  fórmula adaptada à orientação e previsão do PLL seguinte. Cada foto é alinhada
  pela grade 3×3 e as cores são agrupadas por matiz, o que tolera exposição e
  balanço de branco diferentes entre as três capturas.
- **Vídeo 360°**: gira o cubo e o app acumula as faces laterais (fusão por
  adesivo ao longo dos quadros, com a grade 3×3 localizada em cada quadro), pede
  só os dois polos e funde tudo num estado.
- **Revisão em net editável** + validação física (paridade, torções, flips,
  contagem de cores).
- **Solver two-phase** (min2phase, MIT) com solução ≤22 movimentos e verificação
  defensiva.
- **Coach por método**: detecta a etapa atual e devolve a fórmula, com a lista
  de etapas do método (concluídas, etapa atual e próximas) e o **plano completo
  até resolver** — as fórmulas seguintes já calculadas, sem reescanear o cubo:
  - CFOP: cruz (BFS ótimo), F2L (algoritmos + IDA*), **OLL 57**, **PLL 21**;
  - Roux: blocos, **CMLL 42**, **LSE 15**;
  - ZZ: **EOLine** (BFS), ZZF2L com EO, ZBLL/OCLL/PLL;
  - LBL: passo a passo iniciante;
  - Kociemba: sequência completa.
- **Catálogo offline** com **729 casos 3×3** (F2L, OLL, PLL, 2-Look, COLL, CMLL,
  LSE, ELL, **ZBLL 472**), com **prévia do cubo em cada caso** na lista, playback
  3D e progresso “aprendido”.
- **Métricas**:
  - dificuldade 0–100 com as três parcelas detalhadas (distância, peças e
    orientação); cubos aleatórios ficam entre 80 e 100 por natureza;
  - informação condicional em bits;
  - tabela de TPS (1,2 → 12) e tempo potencial;
  - comparação Kociemba × CFOP × Roux × ZZ × LBL.
- **Tudo offline**, sem conta, sem anúncio, sem upload de imagens.
- **3D próprio** (sem biblioteca GPL): cubo isométrico com animação de passos.
- Fallback para **galeria** e **modo manual** (útil em emuladores).

---

## 📦 Download

APK assinado da versão mais recente (Android 8.0+, `minSdk 26`):

[**⬇️ Baixar CubeEye 0.2.5 (APK)**](https://github.com/SamwellOt/Cubeye/releases/latest/download/CubeEye-0.2.5.apk)

Página de releases com notas e checksums:
<https://github.com/SamwellOt/Cubeye/releases>

### 🆕 Novidades da 0.2.5

Versão de correções, depois de uma revisão geral do app.

- **Todo PLL tem fórmula.** O app reconhecia só 84 dos 284 estados possíveis de
  PLL; agora reconhece todos. ZBLL também ficou completo (7488 estados).
- **Plano que encadeia de verdade.** Algumas fórmulas terminavam com o cubo
  girado e estragavam a etapa seguinte. Agora cada uma devolve o cubo à posição
  inicial, e as “Alternativas” já vêm adaptadas ao cubo como ele está na mão.
- **Scanner mais honesto.** Um adesivo branco muito claro não apaga mais a face
  inteira, e leituras duvidosas ou com faces repetidas aparecem com aviso em vez
  de “Estado válido”.
- **Última camada.** Um PLL errado não é mais apresentado como verificado, e a
  separação entre vermelho e laranja foi ajustada.
- **Análise.** Trocar de método durante o cálculo não trava mais a tela, e a
  solução do cubo anterior não aparece mais no cubo novo.
- **Catálogo.** “Girar visão” funciona, a animação de cada variação termina com o
  cubo resolvido e a busca é mantida ao voltar de um caso.
- **Galeria e câmera.** Fotos em retrato são lidas na orientação certa, imagens
  que não abrem mostram erro e a permissão dada nas configurações do Android é
  detectada ao voltar.
- **Testes**: 95 testes JVM, incluindo todos os estados de PLL e os planos dos
  5 métodos aplicados ao pé da letra.

### 🆕 Novidades da 0.2.4

- **Plano completo de fórmulas.** A tela de análise agora mostra **todas as
  etapas seguintes de uma vez**, não só a etapa atual. O app simula o estado
  depois de cada fórmula e monta o “Plano até resolver” (ex.: cruz → F2L × 4 →
  OLL → PLL), então você faz uma etapa e segue a lista **sem escanear o cubo de
  novo** entre elas.
- **Fórmula por etapa, com cópia individual.** Cada etapa do plano tem sua
  própria fórmula e botão de copiar; o botão no topo copia o plano inteiro.
- **Fallback two-phase.** Se uma etapa não tem fórmula única (blocos intuitivos
  do Roux/LBL) ou um caso da última camada não é reconhecido, o plano mostra uma
  sequência two-phase para terminar a partir dali, rotulada “Two-phase ·
  restante”, para o plano nunca ficar incompleto.
- **Troca de método recalcula em segundo plano**, com indicador de cálculo, sem
  travar a tela.
- **Testes**: 63 testes JVM, incluindo um teste que aplica o plano inteiro do
  CFOP e confirma que ele resolve o cubo.

### 🆕 Novidades da 0.2.3

- **Vídeo 360° recomeçado do detector.** Uma face só é aceita quando a **grade
  completa** aparece: as duas linhas internas **e** as duas bordas externas, com
  contraste mínimo e escala coerente com o quadrado-guia. Acabou o recorte fixo
  de emergência que transformava parede, mesa ou fundo em face.
- **Estabilização mais rígida.** A captura automática agora exige **três quadros
  estáveis** seguidos e células mais uniformes, então um quadro tremido ou
  meio-girado não entra mais no escaneamento.
- **“Voltar uma face”.** Novo botão que desfaz **apenas a última captura** — a
  lateral mais recente, a face de cima ou a de baixo — mantendo as anteriores.
  Não é mais preciso recomeçar o giro inteiro por causa de uma leitura ruim;
  “Recomeçar do zero” continua disponível.
- **Testes**: 62 testes JVM (novos casos para o descarte de perfis sem contraste
  e para a remoção da última face).

### 🆕 Novidades da 0.2.2

- **Prévia do cubo na lista de casos.** Cada caso do catálogo agora mostra um
  cubo isométrico ao lado do nome, antes mesmo de abrir a fórmula. Dá para bater
  o olho e reconhecer a forma do caso sem entrar nele.
- **Prévia calculada uma vez só.** O estado representativo de cada caso é
  calculado em segundo plano e guardado em cache, então rolar os 729 casos fica
  leve e a tela de detalhe reaproveita o mesmo estado.
- **Testes**: novo teste garante que todos os 729 casos geram uma prévia válida
  (60 testes JVM no total).

### 🆕 Novidades da 0.2.1

- **Reconhecimento OLL/PLL reescrito de verdade.** Em vez de confiar na cor de
  cada adesivo, o app agora enumera **todos os estados fisicamente válidos** da
  última camada e escolhe o que menos discorda das 15 células visíveis. Isso
  resolve os três motivos reais das falhas anteriores:
  - uma ou duas células com reflexo/vinheta não invalidam mais o caso;
  - o espelhamento **L ↔ B** (que fazia PLL F virar Rb, Gc virar Gd, etc.) é
    decidido pelo custo de cor, não por um limiar fixo;
  - a foto de **U pode estar girada** em qualquer um dos 4 sentidos: o app testa
    as quatro rotações e escolhe a que fecha com F e R.
- **Câmera alinhada com o quadrado-guia.** A prévia usava `FILL_CENTER` e a
  análise lia o quadro inteiro, então o app amostrava uma região **~30% maior**
  do que o quadrado que você via. Agora prévia e análise usam a mesma proporção
  4:3 e o quadro é recortado exatamente como a prévia. O guia e as células
  amostradas passaram a coincidir.
- **Grade 3×3 mais tolerante.** O detector usa o tamanho esperado do guia como
  prior e não exige mais que as bordas externas da face apareçam como linhas
  escuras (coisa que quase nunca acontece em cubo real). O recorte fixo virou
  apenas fallback.
- **Vídeo 360° menos frágil.** A fusão de faces agora compara **matiz** (não
  luminosidade), ignora uma segunda leitura da mesma face em vez de criar uma
  face duplicada, aceita um quadro com uma célula ruim e testa as **4 rotações
  dos polos U e D** (além das ordens de giro) antes de montar o cubo.
- **Testes**: 59 testes JVM, incluindo stress de exposição 0,7–1,3×, ruído,
  vazamento de cor entre adesivos, esquema de cores permutado e foto de U girada
  em 0°/90°/180°/270°.

### 🆕 Novidades da 0.2.0

- **Última camada muito mais confiável**: as três fotos (U, F, R) agora são
  agrupadas por **matiz** em vez de distância Lab completa, então exposição e
  balanço de branco diferentes entre as capturas não quebram mais o
  reconhecimento. Ambiguidades geram alternativas automaticamente e os 78 casos
  OLL/PLL do catálogo passam sob variação de cor.
- **Grade 3×3 adaptativa**: o scanner localiza a grade de cada face (inclusive
  no vídeo 360° e na última camada), rejeita quadros com adesivos misturados e
  usa o recorte fixo só como fallback.
- **Análise mais explicativa**: a dificuldade 0–100 aparece com as três parcelas
  (distância, peças e orientação), e cada método mostra a **lista de próximas
  etapas** em vez de uma barra de progresso.
- **Correções**: “Escanear outro cubo” sempre recomeça na face 1/6; resultados
  obsoletos não vazam mais entre capturas; PLL com *skip + AUF* deixou de ser
  reportado como fora do catálogo; navegação de volta nos casos e ícones
  atualizados.

---

## 🚀 Build

Requisitos: JDK 17+, Android SDK 34, Gradle 8.9 (wrapper incluso).

```bash
./gradlew :app:assembleDebug
# APK em app/build/outputs/apk/debug/app-debug.apk
```

Instalar:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Release (APK sem assinatura, depois alinhado e assinado com a keystore de release):

```bash
./gradlew :app:assembleRelease -x lintVitalAnalyzeRelease -x lintVitalRelease
zipalign -p 4 app/build/outputs/apk/release/app-release-unsigned.apk CubeEye-0.2.5-aligned.apk
apksigner sign --ks cubeye-release.jks --ks-key-alias cubeye \
  --out CubeEye-0.2.5.apk CubeEye-0.2.5-aligned.apk
```

Testes (95 testes JVM):

```bash
./gradlew testDebugUnitTest
```

O `local.properties` precisa apontar para o SDK:

```properties
sdk.dir=/caminho/para/Android/Sdk
```

---

## 🧠 A pergunta das 3–4 faces

O app foi desenhado em cima de um resultado matemático recente
(**Eigler, 2026**, DOI [10.5281/zenodo.23831558](https://doi.org/10.5281/zenodo.23831558)):

- 3 faces adjacentes monocromáticas admitem **96 completações legais**;
- **4 faces nunca** determinam o estado de forma única;
- **5 faces não garantem** reconstrução única;
- **6 faces** são necessárias e suficientes para garantia universal.

Portanto:

- **solução completa** exige 6 faces (ou vídeo com rotação / 2 vistas de 3+3);
- **última camada** pode ser reconhecida com **3 faces** (OLL pela face U;
  PLL por *2-sided recognition* com U + 2 lados). O modo já está implementado;
- **vídeo com rotação** também está implementado: o app acumula as faces
  laterais enquanto o cubo gira e pede os dois polos para fechar as 6;
- o app é honesto: não promete o impossível e explica o porquê na tela de
  configurações.

Leia o levantamento completo em [`docs/PESQUISA.md`](docs/PESQUISA.md).

---

## 🏗️ Arquitetura (resumo)

```
captura → 54 pontos Lab → k-means + Hungarian → FaceletCube
        → validação → CubieCube → min2phase + métricas + coach
```

- **Kotlin + Jetpack Compose + CameraX**.
- Sem OpenCV/TFLite no MVP: geometria e cor em Kotlin puro.
- `min2phase` (Java, MIT) para a solução two-phase.
- Reconhecedor de casos **invariante às 24 orientações**, gerado a partir dos
  próprios algoritmos (inclui `x/y/z`, `M/E/S`).
- O modo de 3 faces enumera as 288 permutações compatíveis da última camada e
  valida a fórmula em todas as que a cor não distingue; o modo vídeo funde observações por adesivo.
- 3D e net desenhados em Compose Canvas.
- 95 testes cobrindo geometria, solver, etapas, F2L, reconhecimento, coach,
  scanner, vídeo e métricas.

Detalhes em [`docs/ARQUITETURA.md`](docs/ARQUITETURA.md).

---

## 📚 Conteúdo

| Documento | Conteúdo |
|---|---|
| [`docs/PESQUISA.md`](docs/PESQUISA.md) | estado da arte, 3–4 faces, projetos, solvers, algoritmos, concorrentes, referências |
| [`docs/ARQUITETURA.md`](docs/ARQUITETURA.md) | módulos, fluxo de dados, matemática, testes, limitações |
| [`docs/ROADMAP.md`](docs/ROADMAP.md) | próximos passos (2 vistas, vídeo, LL 3 faces, smart cube…) |
| [`docs/LICENCAS.md`](docs/LICENCAS.md) | licenças e créditos |

---

## 🧩 Status

| Área | Status |
|---|---|
| Scanner 6 faces + revisão | ✅ |
| Solver two-phase | ✅ |
| CFOP (cruz/F2L/OLL/PLL) | ✅ |
| Roux (CMLL/LSE) | ✅ (FB/SB com dica) |
| ZZ (EOLine/F2L/LL) | ✅ |
| LBL | ✅ (parcial) |
| Catálogo 729 casos | ✅ |
| Métricas/TPS/raridade | ✅ |
| 3D + playback | ✅ |
| Galeria/manual | ✅ |
| Scan 2 vistas (3+3) | 🔜 |
| Vídeo multi-frame | ✅ (4 lados + polos guiados) |
| LL-only (3 faces) | ✅ (OLL + PLL 2-sided) |
| Smart cube BLE | 🔜 |
| 2×2 / 4×4 | 🔜 |

---

## ⚠️ Limitações

- Não resolve a partir de 3–4 faces (impossível em geral; ver acima).
- O modo de última camada assume **F2L resolvido** e usa o esquema padrão de
  opostos (branco/amarelo, vermelho/laranja, verde/azul) para nomear as cores
  que não aparecem nos centros capturados. A ordem/orientação também importa:
  U com a frente para baixo na imagem, e F/R com a última camada para cima.
- O vídeo 360° assume que a face de cima fica para cima e que o giro é em torno
  do eixo vertical. O interruptor “girar para a esquerda” indica o sentido
  preferido; o app também tenta as 24 ordens laterais automaticamente e escolhe
  a que produz um estado fisicamente válido.
- Roux FB/SB são construídos de forma intuitiva; o app mostra as peças e dicas,
  não uma fórmula completa.
- Métodos Petrus/Mehta/APB/LEOR/Nautilus/8533 têm roadmap e catálogo, mas ainda
  não têm reconhecimento de etapa.
- ELL está no catálogo, mas fora do reconhecimento automático (2 casos ambíguos).
- A câmera precisa existir no dispositivo; em emulador, use galeria/manual.

---

## 📄 Licença e créditos

Código do app: uso pessoal/educacional. Componentes de terceiros mantêm suas
licenças:

- **min2phase** — Shuang Chen, licença dupla GPLv3/MIT; usada sob **MIT**.
- **cellonty/cube-trainer** — MIT (390 casos, 1.511 algoritmos).
- **@moishy/algsets** — MIT (472 ZBLL).
- **SpeedCubeDB / CubeSkills** — fonte comunitária dos algoritmos.
- **cube20.org** — distribuição de distâncias.
- **Eigler (2026)** — teorema de reconstrução parcial.
- AndroidX/CameraX/Compose — Apache 2.0.

Veja [`docs/LICENCAS.md`](docs/LICENCAS.md).
