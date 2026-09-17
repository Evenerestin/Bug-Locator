# Bug Locator

Paste a bug report, and Bug Locator lists the five Java files most likely to need a change, with the matching methods. You can then ask a language model about the code it found. Everything runs on your own machine, without API keys.

It searches [Spring Data JPA](https://github.com/spring-projects/spring-data-jpa), and it is tested on 98 real bugs from that project.

![A bug report on the left, and ranked files with their matching methods on the right](docs/screenshot.png)

## Results

For 44 bugs fixed in 2025 and 2026, the search saw only the text of the report and the code from just before the fix. Recall@5 is the share of the files changed by the fix that are among the first five results, out of roughly 200 files.

| Search | Recall@5 (95% CI) | Report names a changed class | It does not | MRR | Median time |
|---|---|---|---|---|---|
| BM25 (keywords) | **63%** (50-77%) | 92% | 35% | 0.60 | 5 ms |
| Embeddings | 60% (47-73%) | 82% | 39% | 0.55 | 42 ms |
| Hybrid of both | 61% (48-75%) | 88% | 35% | 0.58 | 47 ms |
| Hybrid + reranker | 61% (48-74%) | 85% | 37% | 0.47 | 5.4 s |

**Keyword search was as good as anything more complex.** The hybrid looked slightly better on the 54 older bugs used to choose the settings (79% against 76%), but not on the newer ones. All differences are within the margin of error, so 44 bugs cannot show which method is best. They do show that the reranker's five seconds bought nothing here.

The application uses the hybrid, because that choice was made on the older bugs before the final test ran.

What the search still misses:

- **Reports that describe a symptom far from its cause.** "Wrong count query" is fixed in `HqlCountQueryTransformer`, but the search prefers classes that run count queries.
- **Similar classes for three query languages.** Fixes in `EqlQueryRenderer` and `JpqlQueryRenderer` are missed in favor of classes that report grammar errors.
- **Generated code.** Bugs in ahead-of-time compilation are often fixed in `JpaCodeBlocks`, which the reports do not mention.

All numbers are in [eval/results.md](eval/results.md), and the results for each bug in [eval/results.json](eval/results.json).

## Run it

You need JDK 21, Git, curl, [Ollama](https://ollama.com), and about 4 GB of free disk space.

```sh
sh scripts/setup.sh        # downloads the code to search and the models
./mvnw spring-boot:run     # on Windows: .\mvnw.cmd spring-boot:run
```

On Windows, run the setup script in Git Bash. Then open http://localhost:8080. The first start computes the embeddings, which takes a few minutes.

To run the application in a container, keep Ollama running on your machine and use `docker compose up --build` after the setup.

<details>
<summary>Tests and evaluation</summary>

```sh
./mvnw verify                                  # tests, need no models or network
java -jar target/bug-locator.jar dataset       # pairs bug reports with their fixes
java -jar target/bug-locator.jar tune          # compares settings on the older bugs
java -jar target/bug-locator.jar evaluate      # final results on the newer bugs
```

The last two took 6 to 8 minutes each on a laptop with an RTX 3050. Most of that is the reranker, which runs on the CPU.

</details>

## How it works

```mermaid
flowchart LR
    git[Git commit] --> parser[JavaParser] --> chunks[Methods and type outlines]
    chunks --> bm25[Lucene BM25]
    chunks --> vectors[EmbeddingGemma vectors]
    report[Bug report] --> bm25 & vectors
    bm25 & vectors --> fusion[Rank fusion] --> files[Five files]
    files --> llm[Qwen 3.5 4B] --> check[Citation check] --> answer[Explanation or chat answer]
```

- **Whole methods.** Code is split by its syntax tree, so a result is never half a method. Fields and Javadoc of a class form an outline of their own.
- **Names are split into words.** `createCountQuery` also matches "count" and "query".
- **Rank fusion.** BM25 scores and cosine similarities have different scales, so the hybrid combines positions instead.
- **Exact vector search.** Comparing a report with all 3,000 vectors takes milliseconds, so there is no vector database.
- **The language model cannot change the ranking.** It only explains what the search found.
- **Citations are checked.** A reference such as `[QueryUtils.java:754-782]` becomes a link only if the model was shown all those lines. Otherwise it is crossed out.

## How the test data was made

A commit message like "Closes #4425" links a bug report to its fix. The test uses closed issues labeled as bugs, with one fixing commit that changes one to five existing production files. Each search runs on the parent of that commit, read directly from Git, so the fix cannot leak into the index. Unchanged code is parsed and embedded once.

## Limits

- One project, 44 test bugs. Results for other code bases can differ.
- A changed file is not always the cause of a bug. Some fixes include small unrelated edits.
- Reports are used as they are today. Someone may have edited them after the fix.
- The models may have seen this public project during training.
- The quality of explanations and chat answers has not been measured. A valid citation only proves that the lines exist, not that the statement is right.

## License

[MIT](LICENSE). Spring Data JPA and the models are downloaded separately and have their own licenses.
