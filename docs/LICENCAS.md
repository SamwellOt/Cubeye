# Licenças e créditos

## Código do app

O código de CubeEye foi escrito para este projeto. Os componentes de terceiros
abaixo mantêm suas licenças originais.

## min2phase

- Autor: **Shuang Chen (cs0x7f)**
- Repositório: <https://github.com/cs0x7f/min2phase>
- Licença: **dupla GPLv3 / MIT**. Este projeto usa a opção **MIT**.
- Uso: solver two-phase (`app/src/main/java/cs/min2phase/`).
- Texto da licença MIT:

```
Copyright (c) 2023 Chen Shuang

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```

## Base de algoritmos — cellonty/cube-trainer

- Autor: **cellonty**
- Repositório: <https://github.com/cellonty/cube-trainer>
- Licença: **MIT**.
- Uso: F2L, OLL, PLL, 2-Look OLL/PLL, COLL, CMLL, LSE, ELL (390 casos,
  1.511 algoritmos), convertidos para JSON em `assets/algs/`.
- Fonte original dos algoritmos: **SpeedCubeDB**, **CubeSkills**, Kian Mansour e
  Bradley K. Hobbs (CMLL/LSE).

## Base de algoritmos — @moishy/algsets

- Autor: **moishy-r**
- Repositório: <https://github.com/moishy-r/moishy-cubing>
- Licença: **MIT**.
- Uso: **ZBLL 472 casos** (`assets/algs/zbll.json`), com reconhecimento derivado
  dos próprios algoritmos.
- Fonte original: **SpeedCubeDB**.

## Outras fontes de algoritmos

- **SpeedCubeDB** — <https://speedcubedb.com/> — base comunitária.
- **CubeSkills** — <https://cubeskills.com/> — OLL.
- **Roman Strakhov / ZBLL trainer** — referência histórica de ZBLL.
- **AlgDB** — <https://algdb.net/> — referência histórica.
- Algoritmos são sequências de movimentos (fatos), reproduzidos para uso
  educacional; os conjuntos acima têm licenças permissivas.

## Dados matemáticos

- **cube20.org** — distribuição de distâncias e God’s Number (20 HTM, 26 QTM).
  <https://cube20.org/>
- **Eigler, J. (2026)** — *How Much of a Rubik’s Cube Does a Three-Face
  Photograph Determine?* DOI <https://doi.org/10.5281/zenodo.23831558>.
  Usado para explicar o limite de 3–4 faces (não copiamos código).

## Android / Kotlin

- **AndroidX, Jetpack Compose, CameraX** — Apache License 2.0.
- **Kotlin** — Apache License 2.0.
- **kotlinx.serialization / coroutines** — Apache License 2.0.

## Evitamos

- **cubing.js** (GPL-3.0) — não linkado, para manter o app permissivo.
- **NexusTimer** (GPL-3.0) — usado apenas como referência de UI.
- **RubiksCube-TwophaseSolver** (GPL-3.0) — referência conceitual, não linkado.

## Isenção

CubeEye não é afiliado à Rubik’s Brand Ltd. “Rubik’s Cube” é marca de seu
titular. O app é uma ferramenta independente de estudo e speedcubing.
