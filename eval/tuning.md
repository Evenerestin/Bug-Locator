# Tuning

54 bugs fixed from 2021-02-02 to 2024-12-10.

| Search | Recall@5 (95% CI) | not named | named | Recall@1 | Recall@10 | MRR | Method recall@5 | Median time |
|---|---|---|---|---|---|---|---|---|
| BM25, name boost 0.0 | **70%** (59%-81%) | 54% | 83% | 38% | 78% | 0.57 | 50% | 4 ms |
| BM25, name boost 1.0 | **75%** (64%-86%) | 58% | 88% | 50% | 82% | 0.66 | 64% | 4 ms |
| BM25, name boost 2.0 | **76%** (66%-87%) | 53% | 94% | 48% | 78% | 0.65 | 65% | 4 ms |
| BM25, name boost 4.0 | **72%** (61%-83%) | 43% | 94% | 42% | 80% | 0.62 | 55% | 3 ms |
| Embeddings | **69%** (57%-80%) | 51% | 82% | 43% | 75% | 0.62 | 55% | 38 ms |
| Hybrid, name boost 1.0, vector weight 0.3 | **76%** (66%-86%) | 53% | 93% | 53% | 85% | 0.71 | 65% | 42 ms |
| Hybrid, name boost 1.0, vector weight 0.5 | **78%** (67%-88%) | 57% | 93% | 47% | 84% | 0.67 | 68% | 38 ms |
| Hybrid, name boost 1.0, vector weight 0.7 | **77%** (66%-87%) | 57% | 92% | 43% | 82% | 0.64 | 64% | 39 ms |
| Hybrid, name boost 2.0, vector weight 0.3 | **77%** (66%-87%) | 53% | 94% | 51% | 84% | 0.69 | 67% | 39 ms |
| Hybrid, name boost 2.0, vector weight 0.5 | **77%** (66%-87%) | 55% | 93% | 47% | 86% | 0.67 | 65% | 38 ms |
| Hybrid, name boost 2.0, vector weight 0.7 | **79%** (68%-88%) | 57% | 95% | 49% | 82% | 0.68 | 63% | 38 ms |
| Hybrid, reranked top 10 | **73%** (61%-83%) | 45% | 93% | 51% | 84% | 0.67 | 62% | 1845 ms |
| Hybrid, reranked top 30 | **76%** (65%-87%) | 54% | 92% | 47% | 79% | 0.63 | 55% | 5627 ms |

Difference in recall@5 from BM25, name boost 0.0, on the same bugs, in percentage points:

- BM25, name boost 1.0: +4.8 (95% CI +0.5 to +10.5)
- BM25, name boost 2.0: +6.0 (95% CI -2.8 to +15.0)
- BM25, name boost 4.0: +1.7 (95% CI -8.8 to +11.9)
- Embeddings: -1.7 (95% CI -15.7 to +12.2)
- Hybrid, name boost 1.0, vector weight 0.3: +5.7 (95% CI -2.8 to +14.5)
- Hybrid, name boost 1.0, vector weight 0.5: +7.3 (95% CI -3.2 to +18.4)
- Hybrid, name boost 1.0, vector weight 0.7: +6.3 (95% CI -5.4 to +18.1)
- Hybrid, name boost 2.0, vector weight 0.3: +6.3 (95% CI -4.0 to +16.5)
- Hybrid, name boost 2.0, vector weight 0.5: +6.6 (95% CI -3.7 to +17.6)
- Hybrid, name boost 2.0, vector weight 0.7: +8.2 (95% CI -2.9 to +19.6)
- Hybrid, reranked top 10: +2.3 (95% CI -9.7 to +14.2)
- Hybrid, reranked top 30: +5.7 (95% CI -4.2 to +15.7)
