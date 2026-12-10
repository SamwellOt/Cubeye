# Roadmap

## Fase 0 — MVP (entregue)

- [x] Modelo 3D de adesivos + notação completa (`U/D/R/L/F/B`, `M/E/S`, wide,
      `x/y/z`).
- [x] CubieCube, validação física, conversão facelet.
- [x] min2phase (MIT) + verificação da solução.
- [x] Scanner 6 faces com CIELAB + k-means + Hungarian (9 por cor).
- [x] Net editável, validação e modo manual/galeria.
- [x] Cruz e EOLine por BFS exato.
- [x] F2L por pool de algoritmos + IDA* de fallback.
- [x] Reconhecimento OLL/PLL/COLL/CMLL/ZBLL/LSE (672 casos, 0 colisões).
- [x] Coach CFOP/Roux/ZZ/LBL/Kociemba.
- [x] Métricas: dificuldade, raridade, TPS, comparação.
- [x] Catálogo 729 casos 3×3 + playback 3D.
- [x] UI Compose + 3D + net + screenshots.
- [x] 54 testes JVM.

## Fase 1 — Scanner rápido e 3 faces (próximo)

- [ ] **Scan de 2 vistas (3+3)**: uma captura de U/F/R e outra de D/B/L,
      detectando as 3 faces na mesma imagem (contornos + homografia). É o que o
      Cube Magic X faz e cobre as 6 faces em ~2 segundos.
- [x] **Vídeo multi-frame**: o app acumula as faces laterais enquanto o usuário
      gira o cubo (estabilidade por quadro + fusão por adesivo) e pede os dois
      polos no fim. Falta a detecção automática de pose/face na mesma imagem.
- [x] **Modo última camada (3 faces)**: usuário confirma F2L resolvido; captura
      U + F + R; reconhece OLL pela face U e PLL por 2-sided recognition.
- [x] **2-sided PLL**: as 21 permutações compatíveis são enumeradas e a fórmula
      é validada em todas; AUF e orientação são resolvidos pelo reconhecedor.
- [ ] Explicar a limitação de 3–4 faces no onboarding, com o número 96.

## Fase 2 — Completude parcial e confiança

- [ ] Enumerar completações legais para 3/4 faces (backtracking sobre peças
      escondidas + paridade/orientação).
- [ ] Mostrar “X completações compatíveis; confiança 1/X”.
- [ ] Pergunta ativa: escolher o adesivo ambíguo que mais reduz a incerteza.
- [ ] Solução “garantida para o conjunto”? Só quando o conjunto tem 1 estado.
- [ ] Medidor de incerteza em bits (`log2(completions)`).

## Fase 3 — Treino e smart cube

- [ ] **Timer WCA** com inspeção de 15 s, +2/DNF, ao5/ao12/ao100.
- [ ] **Repetição espaçada** (SM-2) para os 729 casos.
- [ ] **Smart cube BLE** (GAN Gen2/3/4, MoYu, QiYi, GoCube):
      mover em tempo real, TPS, splits, replay, validação automática.
- [ ] Análise de solve: pausas, lookahead, reconhecimento vs execução.
- [ ] Treinador de reconhecimento: mostra o caso no cubo físico, usuário
      executa, app confere pelo scanner/smart cube.

## Fase 4 — Mais puzzles e métodos

- [ ] 2×2 (Ortega/CLL/EG) com renderer próprio.
- [ ] 4×4/5×5 (redução, paridades) e Yau.
- [ ] Reconhecimento de etapas para Petrus, Mehta, APB, LEOR, Nautilus, 8533.
- [ ] Roux FB/SB com solver de bloco (IDA* + heurística de subconjuntos).
- [ ] ELL com assinatura mais rica.

## Fase 5 — Produto

- [ ] Persistência de sessões/histórico.
- [ ] Temas claro/escuro, acessibilidade, i18n (PT/EN/ES).
- [ ] Exportar/importar estado e algoritmos.
- [ ] Backend opcional para sync/leaderboards (mantendo o modo offline).
- [ ] Publicação na Play Store (política de privacidade: nenhuma imagem sai).

## Dívida técnica

- [ ] Cachear índices de reconhecimento em disco (hoje são construídos lazy em
      memória; ZBLL pode levar alguns segundos no primeiro uso).
- [ ] Testes instrumentados de câmera e Compose.
- [ ] Benchmarks de F2L/coach em celular real.
- [ ] Migrar persistência para DataStore/Room.
- [ ] Cobrir `CaseDetail` para conjuntos 2×2 (hoje filtrados).
