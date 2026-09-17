# Final results

| Search | Recall@5 (95% CI) | not named | named | Recall@1 | Recall@10 | MRR | Method recall@5 | Median time |
|---|---|---|---|---|---|---|---|---|
| BM25 | **63%** (50%-77%) | 35% | 92% | 43% | 73% | 0.60 | 37% | 5 ms |
| Embeddings | **60%** (47%-73%) | 39% | 82% | 34% | 64% | 0.55 | 31% | 42 ms |
| Hybrid | **61%** (48%-75%) | 35% | 88% | 42% | 68% | 0.58 | 42% | 47 ms |
| Hybrid + reranker | **61%** (48%-74%) | 37% | 85% | 26% | 68% | 0.47 | 33% | 5423 ms |

Difference in recall@5 from BM25, on the same bugs, in percentage points:

- Embeddings: -3.0 (95% CI -13.6 to +6.8)
- Hybrid: -1.9 (95% CI -11.0 to +6.8)
- Hybrid + reranker: -2.3 (95% CI -12.1 to +6.8)
